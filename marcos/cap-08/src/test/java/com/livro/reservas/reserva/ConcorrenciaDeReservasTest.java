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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;

import com.livro.reservas.exception.ExcecaoDominio;
import com.livro.reservas.exception.Problema;
import com.livro.reservas.testes.CenarioDeTeste;
import com.livro.reservas.testes.Corrida;
import com.livro.reservas.testes.SessaoParalela;
import com.livro.reservas.testes.TesteDeIntegracao;

/** Sala Peroba, terça 08/12/2026, 14h às 15h em São Paulo. */
@TesteDeIntegracao
class ConcorrenciaDeReservasTest {

    @Autowired CenarioDeTeste cenario;
    @Autowired ReservaService servico;
    @Autowired DataSource banco;

    @BeforeEach
    void elenco() {
        cenario.elencoDoLivro();
    }

    @RepeatedTest(20)
    void doisPedidosIguaisUmVenceOOutroERecusado() throws Exception {
        List<Object> desfechos = Corrida.disparar(List.of(
                () -> tentar(MARINA, "Planejamento"),
                () -> tentar(RAFAEL, "Entrevista")));

        assertThat(desfechos).containsExactlyInAnyOrder("criada",
                Problema.CONFLITO_DE_HORARIO);
        assertThat(confirmadasNaPerobaAsDuas()).isEqualTo(1);
    }

    @Test
    void pedidoEsperaATravaDaSalaEEnxergaQuemChegouAntes() throws Exception {
        try (var psql = new SessaoParalela(banco)) {
            psql.executar("SELECT id FROM salas WHERE id = 5"
                    + " FOR NO KEY UPDATE");
            inserirReservaDoRafael(psql);
            var pedido = CompletableFuture.supplyAsync(
                    () -> tentar(MARINA, "Planejamento"));

            psql.aguardarEsperando(1);         // o pedido parou na trava
            psql.confirmar();

            assertThat(pedido.get())
                    .isEqualTo(Problema.CONFLITO_DE_HORARIO);   // a RN07
        }
    }

    @Test
    void gravacaoQueContornaATravaEBarradaPelaV4() throws Exception {
        try (var psql = new SessaoParalela(banco)) {
            inserirReservaDoRafael(psql);      // sem travar a sala
            var pedido = CompletableFuture.supplyAsync(
                    () -> tentar(MARINA, "Planejamento"));

            psql.aguardarEsperando(1);         // parou na restrição GiST
            psql.confirmar();

            assertThat(pedido.get())
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .asString().contains("ex_reservas_sem_sobreposicao");
        }
        assertThat(confirmadasNaPerobaAsDuas()).isEqualTo(1);
    }

    @Test
    @Timeout(10)              // sem o lock_timeout, esperaria para sempre
    void travaPresaAlemDoLimiteFazOPedidoDesistir() throws Exception {
        try (var psql = new SessaoParalela(banco)) {
            psql.executar("SELECT id FROM salas WHERE id = 5"
                    + " FOR NO KEY UPDATE");

            long antes = System.nanoTime();
            Object desfecho = tentar(MARINA, "Planejamento");
            Duration tempo = Duration.ofNanos(System.nanoTime() - antes);

            assertThat(desfecho)
                    .isInstanceOf(PessimisticLockingFailureException.class);
            assertThat(tempo).isBetween(Duration.ofMillis(3000),
                    Duration.ofMillis(3500));
        }
    }

    /** "criada", o problema de domínio ou a falha que ninguém previu. */
    private Object tentar(long usuario, String titulo) {
        try {
            servico.criar(new CriarReservaRequest(PEROBA, titulo,
                    sp("2026-12-08T14:00"), sp("2026-12-08T15:00"), 4),
                    usuario);
            return "criada";
        } catch (ExcecaoDominio e) {
            return e.getProblema();
        } catch (RuntimeException e) {
            return e;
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
