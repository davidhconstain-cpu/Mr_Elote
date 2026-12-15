package com.vivanetpay.voice;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class SpokenAmountTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "1|un peso",
            "21|veintiún pesos",
            "100|cien pesos",
            "101|ciento un pesos",
            "1000|mil pesos",
            "1500|mil quinientos pesos",
            "21000|veintiún mil pesos",
            "40000|cuarenta mil pesos",
            "45500|cuarenta y cinco mil quinientos pesos",
            "52000|cincuenta y dos mil pesos",
            "100000|cien mil pesos",
            "125000|ciento veinticinco mil pesos",
            "199999|ciento noventa y nueve mil novecientos noventa y nueve pesos",
            "1000000|un millón de pesos",
            "2500000|dos millones quinientos mil pesos",
            "3000000|tres millones de pesos",
            "20000000|veinte millones de pesos",
            "1000000000|mil millones de pesos",
    })
    void montoEnPalabras(long amount, String expected) {
        assertThat(SpokenAmount.pesos(amount)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"40000", "125000", "1234567"})
    void nuncaLlevaCifrasNiPuntos(long amount) {
        assertThat(SpokenAmount.pesos(amount)).doesNotContainPattern("[0-9.,]");
    }
}
