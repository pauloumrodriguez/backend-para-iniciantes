package com.livro.reservas.reserva;

import static com.livro.reservas.testes.CenarioDeTeste.sp;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;

import com.livro.reservas.testes.CenarioDeTeste;
import com.livro.reservas.testes.ClienteDaApi;
import com.livro.reservas.testes.ClienteDaApi.Resposta;
import com.livro.reservas.testes.Corrida;
import com.livro.reservas.testes.TesteDeIntegracao;

/** Marina reagenda e cancela a reserva 42 ao mesmo tempo. */
@TesteDeIntegracao
class AtualizacaoPerdidaTest {

    static final String REAGENDAR = """
            {"titulo": "Alinhamento com a equipe de Paris",
             "inicio": "2026-12-07T15:00:00-03:00",
             "fim": "2026-12-07T16:00:00-03:00",
             "numeroParticipantes": 6}""";
    static final String CANCELAR = """
            {"motivo": "A equipe de Paris remarcou"}""";

    @Autowired CenarioDeTeste cenario;
    @Autowired ClienteDaApi api;

    String marina;

    @BeforeEach
    void elenco() {
        cenario.elencoDoLivro();
        marina = cenario.tokenDe("marina@empresa.example");
    }

    @RepeatedTest(20)
    void todaRespostaDeSucessoDeixaSuaMarcaNoEstadoFinal() throws Exception {
        List<Resposta> r = Corrida.disparar(List.of(
                () -> api.put(marina, "/api/v1/reservas/42", REAGENDAR),
                () -> api.patch(marina, "/api/v1/reservas/42/cancelamento",
                        CANCELAR)));
        Resposta put = r.get(0);
        Resposta patch = r.get(1);

        Map<String, Object> linha = cenario.jdbc().queryForMap(
                "SELECT status, inicio FROM reservas WHERE id = 42");
        OffsetDateTime inicio = ((java.sql.Timestamp) linha.get("inicio"))
                .toInstant().atZone(CenarioDeTeste.SP).toOffsetDateTime();

        assertThat(patch.status()).isEqualTo(204);
        assertThat(linha.get("status")).isEqualTo("CANCELADA");
        if (put.status() == 200) {                    // PUT, depois PATCH
            assertThat(inicio).isEqualTo(sp("2026-12-07T15:00"));
        } else {                                      // PATCH, depois PUT
            assertThat(put.status()).isEqualTo(409);
            assertThat(put.tipo()).isEqualTo("reserva-ja-cancelada");
            assertThat(inicio).isEqualTo(sp("2026-12-07T10:00"));
        }
    }
}
