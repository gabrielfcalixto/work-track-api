package br.com.gfctech.project_manager.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DocumentosTest {

    @ParameterizedTest(name = "CPF {0} -> {1}")
    @CsvSource({
            "52998224725, true",
            "11144477735, true",
            "52998224724, false",  // dígito errado
            "11111111111, false",  // todos iguais passa na conta mas não é válido
            "123, false"
    })
    void validaCpf(String cpf, boolean esperado) {
        assertThat(Documentos.cpfValido(cpf)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "CNPJ {0} -> {1}")
    @CsvSource({
            "11222333000181, true",
            "45723174000110, true",
            "11222333000182, false",
            "00000000000000, false",
            "1122233300018, false"
    })
    void validaCnpj(String cnpj, boolean esperado) {
        assertThat(Documentos.cnpjValido(cnpj)).isEqualTo(esperado);
    }

    @ParameterizedTest
    @CsvSource({"'11.222.333/0001-81', 11222333000181", "'529.982.247-25', 52998224725"})
    void tiraMascara(String comMascara, String esperado) {
        assertThat(Documentos.somenteDigitos(comMascara)).isEqualTo(esperado);
    }
}
