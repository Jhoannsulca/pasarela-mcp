package pe.coopac.pasarela.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PiiMaskerTest {

    @Test
    void ocultaDatosConocidos() {
        String clean = PiiMasker.text("DNI 99000123, cel +51 900 000 111, a.b@example.com, cuenta 1234-5678-9012-3456");
        assertThat(clean).isEqualTo("DNI [DNI oculto], cel [teléfono oculto], [correo oculto], cuenta [cuenta oculta]");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Crédito de 15000 soles en 2026", "12345678-1234-1234-1234-123456789012", "2026-12-26T03:00:00-05:00", "2026-12-26 08:29:41", "TK-1001", "KB-002"})
    void noTocaLoQueNoEsPersonal(String value) {
        assertThat(PiiMasker.text(value)).isEqualTo(value);
    }

    @Test
    void ocultaRucYCuentasCortas() {
        // El RUC de una persona natural es 10 + DNI + dígito de control.
        assertThat(PiiMasker.text("RUC 10990001231, ahorro 001100000489, cel 51900000111"))
                .isEqualTo("RUC [número oculto], ahorro [número oculto], cel [teléfono oculto]");
    }

    @Test
    void inicialesYUltimosCuatro() {
        assertThat(PiiMasker.initials("Darío  Prueba Demo")).isEqualTo("D. P. D.");
        assertThat(PiiMasker.lastFour("99000123")).isEqualTo("****0123");
        assertThat(PiiMasker.lastFour("123")).isEqualTo("****");
    }
}
