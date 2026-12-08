package com.livro.reservas;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.livro.reservas.testes.CenarioDeTeste;
import com.livro.reservas.testes.ClienteDaApi;
import com.livro.reservas.testes.TesteDeIntegracao;

/** A aplicação montada de verdade tem a mesma borda que a fatia testa. */
@TesteDeIntegracao
class BordaDeProducaoTest {

    static final String PEDIDO = """
            {"salaId": 5, "titulo": "Planejamento",
             "inicio": %s, "fim": "2026-12-08T15:00:00-03:00",
             "numeroParticipantes": 4%s}""";

    @Autowired CenarioDeTeste cenario;
    @Autowired ClienteDaApi api;

    String marina;

    @BeforeEach
    void elenco() {
        cenario.elencoDoLivro();
        marina = cenario.tokenDe("marina@empresa.example");
    }

    @Test
    void respostaTrazInstanteComOffsetDeSaoPaulo() {
        var r = api.get(marina, "/api/v1/reservas/42");

        assertThat(r.json().<String>read("$.inicio"))
                .isEqualTo("2026-12-07T10:00:00-03:00");
    }

    @Test
    void campoDesconhecidoERecusado() {
        var r = api.post(marina, "/api/v1/reservas", PEDIDO.formatted(
                "\"2026-12-08T14:00:00-03:00\"",
                ", \"status\": \"CANCELADA\""));

        assertThat(r.status()).isEqualTo(400);
    }

    @Test
    void instanteNumericoERecusado() {
        var r = api.post(marina, "/api/v1/reservas",
                PEDIDO.formatted("1796749200", ""));

        assertThat(r.status()).isEqualTo(400);
    }
}
