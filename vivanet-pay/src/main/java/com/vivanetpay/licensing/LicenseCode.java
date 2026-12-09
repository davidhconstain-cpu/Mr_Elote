package com.vivanetpay.licensing;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Código de activación firmado con Ed25519 (DP-07). Formato: {@code VP1.<payload base64url>.<firma base64url>}
 * donde el payload son líneas {@code clave=valor} en UTF-8:
 * <pre>
 * id=L-2026-0001        identificador único de la licencia (lo asigna el proveedor)
 * cli=Tienda Doña Ana   nombre del negocio (se muestra en la app)
 * plan=MENSUAL          MENSUAL | ANUAL | BASICO | ...
 * eq=ABCDE-FGHIJ        código de equipo, o * para cualquier equipo
 * exp=2027-01-09        último día de vigencia (inclusive, hora de Colombia)
 * </pre>
 * La app solo trae la clave pública; la privada vive con el proveedor (nunca en el repositorio).
 */
public record LicenseCode(String id, String customer, String plan, String equipment, LocalDate expires,
                          String rawCode) {

    public static final String PREFIX = "VP1.";
    public static final String ANY_EQUIPMENT = "*";

    /** @return true si el código sirve en el equipo dado. */
    public boolean matchesEquipment(String equipmentCode) {
        return ANY_EQUIPMENT.equals(equipment) || normalizeEquipment(equipment).equals(normalizeEquipment(equipmentCode));
    }

    static String normalizeEquipment(String s) {
        return s == null ? "" : s.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
    }

    /** Error de validación con mensaje para el usuario. */
    public static final class InvalidCodeException extends Exception {
        public InvalidCodeException(String message) {
            super(message);
        }
    }

    /** Verifica la firma y decodifica. Acepta espacios y saltos de línea (p. ej. pegado desde WhatsApp). */
    public static LicenseCode parse(String code, PublicKey publicKey) throws InvalidCodeException {
        String clean = code == null ? "" : code.replaceAll("\\s+", "");
        if (!clean.startsWith(PREFIX)) {
            throw new InvalidCodeException("El código no es de Vivanet Pay (debe empezar por " + PREFIX + ").");
        }
        String[] parts = clean.substring(PREFIX.length()).split("\\.");
        if (parts.length != 2) {
            throw new InvalidCodeException("El código está incompleto. Cópialo de nuevo completo.");
        }
        byte[] payload;
        byte[] sig;
        try {
            payload = Base64.getUrlDecoder().decode(parts[0]);
            sig = Base64.getUrlDecoder().decode(parts[1]);
        } catch (IllegalArgumentException e) {
            throw new InvalidCodeException("El código tiene caracteres inválidos. Cópialo de nuevo completo.");
        }
        try {
            Signature v = Signature.getInstance("Ed25519");
            v.initVerify(publicKey);
            v.update(payload);
            if (!v.verify(sig)) {
                throw new InvalidCodeException("El código no es válido (firma incorrecta). Verifica que esté completo.");
            }
        } catch (GeneralSecurityException e) {
            throw new InvalidCodeException("El código no es válido (firma incorrecta). Verifica que esté completo.");
        }
        Map<String, String> f = fields(new String(payload, StandardCharsets.UTF_8));
        String id = f.get("id");
        String plan = f.get("plan");
        String eq = f.get("eq");
        String exp = f.get("exp");
        if (blank(id) || blank(plan) || blank(eq) || blank(exp)) {
            throw new InvalidCodeException("El código no tiene todos los datos de la licencia.");
        }
        LocalDate expires;
        try {
            expires = LocalDate.parse(exp);
        } catch (DateTimeParseException e) {
            throw new InvalidCodeException("El código tiene una fecha de vencimiento inválida.");
        }
        return new LicenseCode(id, f.getOrDefault("cli", ""), plan.toUpperCase(Locale.ROOT), eq, expires, clean);
    }

    /** Emite un código (herramienta del proveedor y pruebas). */
    public static String issue(PrivateKey privateKey, String id, String customer, String plan, String equipment,
                               LocalDate expires) {
        Map<String, String> f = new LinkedHashMap<>();
        f.put("id", id);
        f.put("cli", customer == null ? "" : customer);
        f.put("plan", plan.toUpperCase(Locale.ROOT));
        f.put("eq", equipment);
        f.put("exp", expires.toString());
        StringBuilder sb = new StringBuilder();
        f.forEach((k, v) -> sb.append(k).append('=').append(v.replaceAll("[\\r\\n]", " ").strip()).append('\n'));
        byte[] payload = sb.toString().getBytes(StandardCharsets.UTF_8);
        try {
            Signature s = Signature.getInstance("Ed25519");
            s.initSign(privateKey);
            s.update(payload);
            Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
            return PREFIX + enc.encodeToString(payload) + "." + enc.encodeToString(s.sign());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo firmar la licencia", e);
        }
    }

    public static PublicKey publicKey(String base64X509) {
        try {
            return KeyFactory.getInstance("Ed25519").generatePublic(
                    new X509EncodedKeySpec(Base64.getDecoder().decode(base64X509.strip())));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("Clave pública de licencias inválida", e);
        }
    }

    public static PrivateKey privateKey(String base64Pkcs8) {
        try {
            return KeyFactory.getInstance("Ed25519").generatePrivate(
                    new PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64Pkcs8.strip())));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("Clave privada de licencias inválida", e);
        }
    }

    /** Clave pública oficial incluida en la aplicación. */
    public static PublicKey officialPublicKey() {
        return publicKey(OFFICIAL_PUBLIC_KEY);
    }

    /** Clave pública Ed25519 (X.509, base64). La privada correspondiente la guarda solo el proveedor. */
    static final String OFFICIAL_PUBLIC_KEY = "MCowBQYDK2VwAyEAJcAd4s/z2wSEPzwmZRWSilifZBmhuTHuzkZ+M6+Q0xA=";

    private static Map<String, String> fields(String text) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String line : text.split("\n")) {
            int i = line.indexOf('=');
            if (i > 0) {
                m.put(line.substring(0, i).strip(), line.substring(i + 1).strip());
            }
        }
        return m;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    static Optional<String> planLabel(String plan) {
        return Optional.ofNullable(switch (plan == null ? "" : plan) {
            case "MENSUAL" -> "Mensual";
            case "ANUAL" -> "Anual";
            case "BASICO" -> "Básico";
            case "PRUEBA" -> "Prueba extendida";
            default -> null;
        });
    }
}
