package com.vivanetpay.licensing;

import com.vivanetpay.persistence.AuditRepository;
import com.vivanetpay.persistence.Database;
import com.vivanetpay.persistence.LicenseRepository;
import com.vivanetpay.support.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LicenseServiceTest {
    @TempDir
    Path dir;
    private KeyPair keys;
    private Database db;

    @BeforeEach
    void setUp() throws Exception {
        keys = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
    }

    private LicenseService service(MutableClock clock) {
        if (db == null) {
            db = Database.openAndMigrate(dir.resolve("lic.db"));
        }
        return new LicenseService(db, new LicenseRepository(), new AuditRepository(db), clock, keys.getPublic());
    }

    private String code(String equipment, LocalDate exp) {
        return LicenseCode.issue(keys.getPrivate(), "L-0001", "Tienda Doña Ana", "MENSUAL", equipment, exp);
    }

    @Test
    void pruebaDeUnMesYVencimiento() {
        MutableClock clock = new MutableClock(Instant.parse("2026-11-22T15:00:00Z"));
        LicenseService s = service(clock);
        LicenseInfo first = s.check();
        assertThat(first.status()).isEqualTo(LicenseStatus.PRUEBA_ACTIVA);
        assertThat(first.daysRemaining()).isEqualTo(30);
        assertThat(first.trialEndsAt()).isEqualTo(Instant.parse("2026-12-22T15:00:00Z"));
        assertThat(first.expiringSoon()).isFalse();
        assertThat(first.equipmentCode()).matches("[A-Z2-9]{5}-[A-Z2-9]{5}");

        clock.advance(Duration.ofDays(26));
        assertThat(s.check().expiringSoon()).as("recordatorio los últimos 5 días").isTrue();
        clock.advance(Duration.ofDays(3));
        assertThat(s.check().daysRemaining()).isEqualTo(1);
        clock.advance(Duration.ofDays(1).plusSeconds(1));
        LicenseInfo expired = s.check();
        assertThat(expired.status()).isEqualTo(LicenseStatus.PRUEBA_VENCIDA);
        assertThat(expired.status().allowsCapture()).isFalse();
        assertThat(expired.message()).contains(first.equipmentCode());
        assertThat(expired.trialStartedAt()).as("reiniciar no reinicia la prueba").isEqualTo(first.trialStartedAt());
        assertThat(s.check().equipmentCode()).as("el código de equipo es estable").isEqualTo(first.equipmentCode());
    }

    @Test
    void pruebaAnteriorDe14DiasSeExtiendeAUnMes() {
        Instant start = Instant.parse("2026-11-22T15:00:00Z");
        MutableClock clock = new MutableClock(start.plus(Duration.ofDays(20)));
        LicenseService s = service(clock);
        db.inTransaction(c -> {
            new LicenseRepository().upsert(c, new LicenseRepository.Row(LicenseService.LOCAL_TRIAL_ID,
                    LicenseStatus.PRUEBA_VENCIDA.name(), start, start.plus(Duration.ofDays(14)), start, start, start));
            return null;
        });
        LicenseInfo info = s.check();
        assertThat(info.status()).isEqualTo(LicenseStatus.PRUEBA_ACTIVA);
        assertThat(info.trialEndsAt()).isEqualTo(start.plus(Duration.ofDays(30)));
        assertThat(info.daysRemaining()).isEqualTo(10);
    }

    @Test
    void activarCodigoValidoHastaSuVencimientoConGracia() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-09T15:00:00Z"));
        LicenseService s = service(clock);
        String eq = s.equipmentCode();
        var r = s.activate("  " + code(eq.toLowerCase(), LocalDate.parse("2027-01-08")).replaceAll("(.{40})", "$1\n"));
        assertThat(r).isInstanceOf(LicenseService.ActivationResult.Activated.class);
        LicenseInfo info = ((LicenseService.ActivationResult.Activated) r).info();
        assertThat(info.status()).isEqualTo(LicenseStatus.ACTIVA);
        assertThat(info.customer()).isEqualTo("Tienda Doña Ana");
        assertThat(info.planLabel()).isEqualTo("Mensual");
        assertThat(info.message()).contains("08/01/2027");
        // fin del 8 de enero en hora de Colombia
        assertThat(info.licenseExpiresAt()).isEqualTo(Instant.parse("2027-01-09T05:00:00Z"));

        clock.set(Instant.parse("2027-01-09T04:59:00Z"));
        assertThat(s.check().status()).isEqualTo(LicenseStatus.ACTIVA);
        clock.set(Instant.parse("2027-01-10T12:00:00Z"));
        LicenseInfo grace = s.check();
        assertThat(grace.status()).as("días de gracia").isEqualTo(LicenseStatus.ACTIVA);
        assertThat(grace.expiringSoon()).isTrue();
        assertThat(grace.message()).contains("gracia");
        clock.set(Instant.parse("2027-01-12T05:00:00Z"));
        LicenseInfo vencida = s.check();
        assertThat(vencida.status()).isEqualTo(LicenseStatus.LICENCIA_VENCIDA);
        assertThat(vencida.status().allowsCapture()).isFalse();

        // renovación: un código nuevo extiende
        var renew = s.activate(LicenseCode.issue(keys.getPrivate(), "L-0002", "Tienda Doña Ana", "ANUAL", eq,
                LocalDate.parse("2028-01-11")));
        assertThat(((LicenseService.ActivationResult.Activated) renew).info().status()).isEqualTo(LicenseStatus.ACTIVA);
        assertThat(s.check().planLabel()).isEqualTo("Anual");
    }

    @Test
    void rechazaCodigoDeOtroEquipoAlteradoOVencido() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-09T15:00:00Z"));
        LicenseService s = service(clock);
        String eq = s.equipmentCode();
        assertThat(reason(s.activate(code("ZZZZZ-ZZZZZ", LocalDate.parse("2027-01-08"))))).contains("otro equipo")
                .contains(eq);
        String good = code(eq, LocalDate.parse("2027-01-08"));
        String tampered = good.substring(0, 10) + (good.charAt(10) == 'A' ? 'B' : 'A') + good.substring(11);
        assertThat(reason(s.activate(tampered))).contains("no es válido");
        assertThat(reason(s.activate("hola"))).contains("VP1.");
        assertThat(reason(s.activate(code(eq, LocalDate.parse("2026-12-01"))))).contains("venció");
        try {
            KeyPair other = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
            assertThat(reason(s.activate(LicenseCode.issue(other.getPrivate(), "X", "", "ANUAL", eq,
                    LocalDate.parse("2030-01-01"))))).as("firmado con otra clave").contains("firma");
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
        assertThat(s.check().status()).isEqualTo(LicenseStatus.PRUEBA_ACTIVA);
    }

    @Test
    void codigoParaCualquierEquipo() {
        LicenseService s = service(new MutableClock(Instant.parse("2026-12-09T15:00:00Z")));
        assertThat(s.activate(code(LicenseCode.ANY_EQUIPMENT, LocalDate.parse("2027-12-09"))))
                .isInstanceOf(LicenseService.ActivationResult.Activated.class);
    }

    @Test
    void editarLaBaseNoExtiendeLaLicencia() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-09T15:00:00Z"));
        LicenseService s = service(clock);
        s.activate(code(s.equipmentCode(), LocalDate.parse("2027-01-08")));
        db.inTransaction(c -> {
            try (var st = c.createStatement()) {
                st.executeUpdate("UPDATE license_activation SET expires_at = 4102444800000"); // 2100
            }
            return null;
        });
        clock.set(Instant.parse("2027-02-01T00:00:00Z"));
        assertThat(s.check().status()).isEqualTo(LicenseStatus.LICENCIA_VENCIDA);
    }

    @Test
    void relojHaciaAtrasMarcaSospechosoYUnCodigoValidoLoResuelve() {
        MutableClock clock = new MutableClock(Instant.parse("2026-11-22T15:00:00Z"));
        LicenseService s = service(clock);
        s.check();
        clock.advance(Duration.ofDays(5));
        s.check();
        clock.set(Instant.parse("2026-11-23T15:00:00Z")); // retrocede 4 días
        assertThat(s.check().status()).isEqualTo(LicenseStatus.SOSPECHOSO);
        clock.set(Instant.parse("2026-11-28T15:00:00Z")); // vuelve a la fecha correcta
        assertThat(s.check().status()).as("SOSPECHOSO es persistente").isEqualTo(LicenseStatus.SOSPECHOSO);
        s.activate(code(s.equipmentCode(), LocalDate.parse("2026-12-28")));
        assertThat(s.check().status()).isEqualTo(LicenseStatus.ACTIVA);
    }

    @Test
    void retrocederElRelojNoAlargaLaLicencia() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-09T15:00:00Z"));
        LicenseService s = service(clock);
        s.activate(code(s.equipmentCode(), LocalDate.parse("2027-01-08")));
        clock.set(Instant.parse("2027-01-20T15:00:00Z"));
        assertThat(s.check().status()).isEqualTo(LicenseStatus.LICENCIA_VENCIDA);
        clock.set(Instant.parse("2027-01-05T15:00:00Z"));
        assertThat(s.check().status().allowsCapture()).isFalse();
    }

    @Test
    void pequenosAjustesDeRelojSeTolerean() {
        MutableClock clock = new MutableClock(Instant.parse("2026-11-22T15:00:00Z"));
        LicenseService s = service(clock);
        s.check();
        clock.advance(Duration.ofMinutes(-3));
        assertThat(s.check().status()).isEqualTo(LicenseStatus.PRUEBA_ACTIVA);
    }

    @Test
    void laClavePublicaOficialEsValida() {
        assertThat(LicenseCode.officialPublicKey().getAlgorithm()).isIn("Ed25519", "EdDSA");
        assertThatThrownBy(() -> LicenseCode.publicKey("xx")).isInstanceOf(IllegalStateException.class);
    }

    private static String reason(LicenseService.ActivationResult r) {
        assertThat(r).isInstanceOf(LicenseService.ActivationResult.Rejected.class);
        return ((LicenseService.ActivationResult.Rejected) r).reason();
    }
}
