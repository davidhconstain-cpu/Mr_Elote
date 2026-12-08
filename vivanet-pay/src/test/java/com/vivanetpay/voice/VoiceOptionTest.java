package com.vivanetpay.voice;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VoiceOptionTest {

    @Test
    void interpretaLaListaDeVocesDePowerShell() {
        String reply = "VOICES:" + PowerShellText.b64("Microsoft Sabina Desktop") + "~es-MX~Female,"
                + PowerShellText.b64("Microsoft Zira Desktop") + "~en-US~Female,"
                + PowerShellText.b64("Voz, con | raros~") + "~es-CO~Male,"
                + "basura,~es-ES~Male," + "%%%~es-ES~Male";
        var list = PowerShellText.parseVoices(reply);
        assertThat(list).extracting(VoiceOption::name)
                .containsExactly("Microsoft Sabina Desktop", "Microsoft Zira Desktop", "Voz, con | raros~");
        assertThat(list.get(0).spanish()).isTrue();
        assertThat(list.get(1).spanish()).isFalse();
        assertThat(list.get(0).label()).isEqualTo("Sabina (español de México, mujer)");
        assertThat(PowerShellText.parseVoices("VOICES:")).isEmpty();
        assertThatThrownBy(() -> PowerShellText.parseVoices("ERR:x")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void elScriptAtiendeElComandoVoices() {
        assertThat(PowerShellText.serverScript()).contains("'VOICES'").contains("GetInstalledVoices");
        assertThat(PowerShellText.voicesCommand()).isEqualTo("VOICES");
    }
}
