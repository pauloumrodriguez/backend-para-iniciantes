package com.livro.reservas.reserva;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

import com.livro.reservas.testes.CenarioDeTeste;
import com.livro.reservas.testes.ClienteDaApi;
import com.livro.reservas.testes.TesteDeIntegracao;

/** A RN07 no banco de verdade: Cedro, segunda 07/12, 10h às 11h. */
@TesteDeIntegracao
class ConflitoDeHorarioTest {

    @Autowired CenarioDeTeste cenario;
    @Autowired ClienteDaApi api;

    @BeforeEach
    void elenco() {
        cenario.elencoDoLivro();          // reserva 42 de Marina
    }

    @ParameterizedTest(name = "{0} às {1}: {2}")
    @CsvSource({
            "09:00, 10:00, 201",          // encostada antes
            "11:00, 12:00, 201",          // encostada depois
            "10:30, 11:30, 409",          // sobreposição parcial
            "09:30, 10:01, 409",          // um minuto basta
            "09:00, 12:00, 409"})         // contém a 42
    void intervalosSemiabertos(String inicio, String fim, int status) {
        var r = api.post(cenario.tokenDe("rafael@empresa.example"),
                "/api/v1/reservas", """
                {"salaId": 3, "titulo": "Entrevista",
                 "inicio": "2026-12-07T%s:00-03:00",
                 "fim": "2026-12-07T%s:00-03:00",
                 "numeroParticipantes": 3}""".formatted(inicio, fim));

        assertThat(r.status()).isEqualTo(status);
    }
}
