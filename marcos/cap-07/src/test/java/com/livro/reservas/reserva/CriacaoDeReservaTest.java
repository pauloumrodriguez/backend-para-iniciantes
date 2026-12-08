package com.livro.reservas.reserva;

import static com.livro.reservas.testes.CenarioDeTeste.CEDRO;
import static com.livro.reservas.testes.CenarioDeTeste.MARINA;
import static com.livro.reservas.testes.CenarioDeTeste.sp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.OffsetDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.livro.reservas.exception.ExcecaoDominio;
import com.livro.reservas.exception.Problema;
import com.livro.reservas.testes.CenarioDeTeste;
import com.livro.reservas.testes.TesteDeIntegracao;

/** O caso de uso inteiro, montado pelo Spring, contra o banco de verdade. */
@TesteDeIntegracao
class CriacaoDeReservaTest {

    /** Terça-feira, 08/12/2026, 14h em São Paulo. */
    static final OffsetDateTime TERCA_14H = sp("2026-12-08T14:00");

    @Autowired CenarioDeTeste cenario;
    @Autowired ReservaService servico;

    @BeforeEach
    void elenco() {
        cenario.elencoDoLivro();          // a reserva 42 já existe
    }

    @Test
    void criaAReservaDeMarina() {
        Reserva reserva = servico.criar(new CriarReservaRequest(CEDRO,
                "Revisão de sprint", TERCA_14H, TERCA_14H.plusHours(1), 6),
                MARINA);

        assertThat(reserva.getId()).isEqualTo(43L);     // gerado pelo banco
        assertThat(reserva.getStatus()).isEqualTo(StatusReserva.CONFIRMADA);
        assertThat(reserva.getUsuario().getId()).isEqualTo(MARINA);
        assertThat(reserva.getSala().getId()).isEqualTo(CEDRO);
        assertThat(reserva.getInicio())
                .isEqualTo(Instant.parse("2026-12-08T17:00:00Z"));
        assertThat(reserva.getFim())
                .isEqualTo(Instant.parse("2026-12-08T18:00:00Z"));
        assertThat(reservasNoBanco()).isEqualTo(2);
    }

    @Test
    void oMesmoInstanteEscritoEmOutroFusoGeraAMesmaReserva() {
        OffsetDateTime paris =
                OffsetDateTime.parse("2026-12-08T18:00:00+01:00");

        Reserva reserva = servico.criar(new CriarReservaRequest(CEDRO,
                "Revisão de sprint", paris, paris.plusHours(1), 6), MARINA);

        assertThat(reserva.getInicio())
                .isEqualTo(Instant.parse("2026-12-08T17:00:00Z"));
    }

    @Test
    void recusaSalaQueNaoExiste() {
        assertThatThrownBy(() -> servico.criar(new CriarReservaRequest(99L,
                "Revisão", TERCA_14H, TERCA_14H.plusHours(1), 4), MARINA))
                .isInstanceOf(ExcecaoDominio.class)
                .extracting("problema")
                .isEqualTo(Problema.RECURSO_NAO_ENCONTRADO);
        assertThat(reservasNoBanco()).isEqualTo(1);
    }

    @Test
    void aPrimeiraRegraVioladaEAQueResponde() {
        // sábado futuro, 15 minutos: viola a RN04 e a RN05
        OffsetDateTime sabado = sp("2026-12-05T10:00");
        assertThatThrownBy(() -> servico.criar(
                pedido(sabado, sabado.plusMinutes(15)), MARINA))
                .extracting("problema")
                .isEqualTo(Problema.DURACAO_FORA_DOS_LIMITES);

        // sábado passado, 15 minutos: viola a RN03, a RN04 e a RN05
        OffsetDateTime passado = sp("2026-11-28T10:00");
        assertThatThrownBy(() -> servico.criar(
                pedido(passado, passado.plusMinutes(15)), MARINA))
                .extracting("problema")
                .isEqualTo(Problema.PERIODO_INCONSISTENTE);
    }

    @Test
    void intervaloImpossivelERecusadoAntesDeProcurarASala() {
        OffsetDateTime sabado = sp("2026-12-05T10:00");

        assertThatThrownBy(() -> servico.criar(new CriarReservaRequest(99L,
                "Revisão", sabado, sabado.plusHours(1), 4), MARINA))
                .extracting("problema")
                .isEqualTo(Problema.FORA_DO_HORARIO_DE_FUNCIONAMENTO);
    }

    @Test
    void asRegrasDeReservaValemDepoisDeASalaSerEncontrada() {
        assertThatThrownBy(() -> servico.criar(new CriarReservaRequest(CEDRO,
                "Revisão", TERCA_14H, TERCA_14H.plusHours(1), 11), MARINA))
                .extracting("problema")
                .isEqualTo(Problema.CAPACIDADE_EXCEDIDA);
        assertThat(reservasNoBanco()).isEqualTo(1);
    }

    /** Um pedido válido para a sala Cedro, a não ser pelo intervalo. */
    static CriarReservaRequest pedido(OffsetDateTime inicio,
            OffsetDateTime fim) {
        return new CriarReservaRequest(CEDRO, "Revisão", inicio, fim, 4);
    }

    private int reservasNoBanco() {
        return cenario.jdbc().queryForObject(
                "SELECT count(*) FROM reservas", Integer.class);
    }
}
