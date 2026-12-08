package com.livro.reservas.reserva;

import static com.livro.reservas.testes.CenarioDeTeste.MARINA;
import static com.livro.reservas.testes.CenarioDeTeste.PEROBA;
import static com.livro.reservas.testes.CenarioDeTeste.RAFAEL;
import static com.livro.reservas.testes.CenarioDeTeste.sp;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;

import com.livro.reservas.testes.CenarioDeTeste;
import com.livro.reservas.testes.ClienteDaApi;
import com.livro.reservas.testes.ClienteDaApi.Resposta;
import com.livro.reservas.testes.Corrida;
import com.livro.reservas.testes.SessaoParalela;
import com.livro.reservas.testes.TesteDeIntegracao;

@TesteDeIntegracao
class ConcorrenciaDeReservasTest {

    /** Sala Peroba, terça 08/12/2026, 14h às 15h em São Paulo. */
    static final String PEDIDO = """
            {"salaId": 5, "titulo": "%s",
             "inicio": "2026-12-08T14:00:00-03:00",
             "fim": "2026-12-08T15:00:00-03:00",
             "numeroParticipantes": 4}""";

    @Autowired CenarioDeTeste cenario;
    @Autowired ClienteDaApi api;
    @Autowired DataSource banco;

    String marina;
    String rafael;

    @BeforeEach
    void elenco() {
        cenario.elencoDoLivro();
        marina = cenario.tokenDe("marina@empresa.example");
        rafael = cenario.tokenDe("rafael@empresa.example");
    }

    @RepeatedTest(20)
    void doisPedidosIguaisUmVenceOOutroRecebe409() throws Exception {
        List<Resposta> respostas = Corrida.disparar(List.of(
                () -> api.post(marina, "/api/v1/reservas",
                        PEDIDO.formatted("Planejamento")),
                () -> api.post(rafael, "/api/v1/reservas",
                        PEDIDO.formatted("Entrevista"))));

        assertThat(respostas).extracting(Resposta::status)
                .containsExactlyInAnyOrder(201, 409);
        Resposta recusada = respostas.stream()
                .filter(r -> r.status() == 409).findFirst().orElseThrow();
        assertThat(recusada.tipo()).isEqualTo("conflito-de-horario");
        assertThat(recusada.json().<String>read("$.regra")).isEqualTo("RN07");
        assertThat(confirmadasNaPerobaAsDuas()).isEqualTo(1);
    }

    @Test
    void pedidoEsperaATravaDaSalaEEnxergaQuemChegouAntes() throws Exception {
        try (var psql = new SessaoParalela(banco)) {
            psql.executar("SELECT id FROM salas WHERE id = 5"
                    + " FOR NO KEY UPDATE");
            inserirReservaDoRafael(psql);

            var pedido = CompletableFuture.supplyAsync(() -> api.post(marina,
                    "/api/v1/reservas", PEDIDO.formatted("Planejamento")));
            psql.aguardarEsperando(1);         // a requisição parou na trava
            psql.confirmar();

            Resposta r = pedido.get();
            assertThat(r.status()).isEqualTo(409);
            assertThat(r.json().<String>read("$.detail"))
                    .contains("2026-12-08T14:00-03:00");    // a regra RN07
        }
    }

    @Test
    void gravacaoQueContornaATravaEBarradaPelaV4() throws Exception {
        try (var psql = new SessaoParalela(banco)) {
            inserirReservaDoRafael(psql);      // sem travar a sala

            var pedido = CompletableFuture.supplyAsync(() -> api.post(marina,
                    "/api/v1/reservas", PEDIDO.formatted("Planejamento")));
            psql.aguardarEsperando(1);         // parou na restrição GiST
            psql.confirmar();

            Resposta r = pedido.get();
            assertThat(r.status()).isEqualTo(409);
            assertThat(r.tipo()).isEqualTo("conflito-de-horario");
            assertThat(r.json().<String>read("$.regra")).isEqualTo("RN07");
            assertThat(r.json().<String>read("$.detail"))
                    .endsWith("se sobrepõe ao intervalo pedido.");  // handler
        }
        assertThat(confirmadasNaPerobaAsDuas()).isEqualTo(1);
    }

    @Test
    @Timeout(10)              // sem o lock_timeout, esperaria para sempre
    void travaPresaAlemDoLimiteViraRecursoOcupado() throws Exception {
        try (var psql = new SessaoParalela(banco)) {
            psql.executar("SELECT id FROM salas WHERE id = 5"
                    + " FOR NO KEY UPDATE");

            Resposta r = api.post(marina, "/api/v1/reservas",
                    PEDIDO.formatted("Planejamento"));

            assertThat(r.status()).isEqualTo(409);
            assertThat(r.tipo()).isEqualTo("recurso-ocupado");
            assertThat(r.tempo()).isBetween(Duration.ofMillis(3000),
                    Duration.ofMillis(3500));
        }
    }

    private void inserirReservaDoRafael(SessaoParalela psql) {
        psql.atualizar("""
                INSERT INTO reservas (usuario_id, sala_id, titulo,
                    numero_participantes, inicio, fim, status,
                    criado_em, atualizado_em)
                VALUES (?, ?, 'Entrevista', 3, ?, ?, 'CONFIRMADA',
                    now(), now())""", RAFAEL, PEROBA,
                sp("2026-12-08T14:00"), sp("2026-12-08T15:00"));
    }

    private int confirmadasNaPerobaAsDuas() {
        return cenario.jdbc().queryForObject("""
                SELECT count(*) FROM reservas
                 WHERE sala_id = 5 AND status = 'CONFIRMADA'
                   AND inicio = ?""", Integer.class, sp("2026-12-08T14:00"));
    }
}
