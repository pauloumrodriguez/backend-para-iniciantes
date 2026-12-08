package com.livro.reservas.reserva;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.livro.reservas.exception.ExcecaoDominio;
import com.livro.reservas.exception.Problema;
import com.livro.reservas.reserva.validacao.OrdemDasRegrasDeReserva;
import com.livro.reservas.sala.Sala;
import com.livro.reservas.sala.SalaRepository;
import com.livro.reservas.sala.validacao.OrdemDasRegrasDePeriodo;
import com.livro.reservas.usuario.Usuario;

class ReservaServiceTest {

    /** Quinta-feira, 03/12/2026, 9h em São Paulo. */
    static final Instant AGORA = Instant.parse("2026-12-03T12:00:00Z");
    static final ZoneId SP = ZoneId.of("America/Sao_Paulo");

    /** Segunda-feira, 07/12/2026, 10h em São Paulo. */
    static final OffsetDateTime SEGUNDA_10H =
            OffsetDateTime.parse("2026-12-07T10:00:00-03:00");

    static final Usuario MARINA =
            new Usuario(2L, "Marina Souza", "marina@empresa.example");

    ReservaRepository reservas;
    ReservaService servico;

    @BeforeEach
    void montar() {
        reservas = new ReservaRepository();
        SalaRepository salas = new SalaRepository();
        salas.salvar(new Sala(3L, "Sala Cedro", 10, "Bloco B, 2º andar",
                "Projetor, videoconferência"));
        Clock relogio = Clock.fixed(AGORA, ZoneOffset.UTC);
        servico = new ReservaService(reservas, salas,
                OrdemDasRegrasDePeriodo.montar(relogio, SP),
                OrdemDasRegrasDeReserva.montar(reservas, SP));
    }

    @Test
    void criaAReservaDeMarina() {
        Reserva reserva = servico.criar(new CriarReservaRequest(3L,
                "Alinhamento com a equipe de Paris", SEGUNDA_10H,
                SEGUNDA_10H.plusHours(1), 6), MARINA);

        assertThat(reserva.getStatus()).isEqualTo(StatusReserva.CONFIRMADA);
        assertThat(reserva.getUsuario()).isSameAs(MARINA);
        assertThat(reserva.getSala().getId()).isEqualTo(3L);
        assertThat(reserva.getInicio())
                .isEqualTo(Instant.parse("2026-12-07T13:00:00Z"));
        assertThat(reserva.getFim())
                .isEqualTo(Instant.parse("2026-12-07T14:00:00Z"));
        assertThat(reservas.listarTodas()).containsExactly(reserva);
    }

    @Test
    void oMesmoInstanteEscritoEmOutroFusoGeraAMesmaReserva() {
        OffsetDateTime paris =
                OffsetDateTime.parse("2026-12-07T14:00:00+01:00");

        Reserva reserva = servico.criar(new CriarReservaRequest(3L,
                "Alinhamento com a equipe de Paris", paris,
                paris.plusHours(1), 6), MARINA);

        assertThat(reserva.getInicio())
                .isEqualTo(Instant.parse("2026-12-07T13:00:00Z"));
    }

    @Test
    void recusaSalaQueNaoExiste() {
        assertThatThrownBy(() -> servico.criar(new CriarReservaRequest(99L,
                "Revisão", SEGUNDA_10H, SEGUNDA_10H.plusHours(1), 4), MARINA))
                .isInstanceOf(ExcecaoDominio.class)
                .extracting("problema")
                .isEqualTo(Problema.RECURSO_NAO_ENCONTRADO);
        assertThat(reservas.listarTodas()).isEmpty();
    }

    @Test
    void aPrimeiraRegraVioladaEAQueResponde() {
        // sábado futuro, 15 minutos: viola a RN04 e a RN05
        OffsetDateTime sabado =
                OffsetDateTime.parse("2026-12-05T10:00:00-03:00");
        assertThatThrownBy(() -> servico.criar(
                pedido(sabado, sabado.plusMinutes(15)), MARINA))
                .extracting("problema")
                .isEqualTo(Problema.DURACAO_FORA_DOS_LIMITES);

        // sábado passado, 15 minutos: viola a RN03, a RN04 e a RN05
        OffsetDateTime passado =
                OffsetDateTime.parse("2026-11-28T10:00:00-03:00");
        assertThatThrownBy(() -> servico.criar(
                pedido(passado, passado.plusMinutes(15)), MARINA))
                .extracting("problema")
                .isEqualTo(Problema.PERIODO_INCONSISTENTE);
    }

    @Test
    void intervaloImpossivelERecusadoAntesDeProcurarASala() {
        OffsetDateTime sabado =
                OffsetDateTime.parse("2026-12-05T10:00:00-03:00");

        assertThatThrownBy(() -> servico.criar(new CriarReservaRequest(99L,
                "Revisão", sabado, sabado.plusHours(1), 4), MARINA))
                .extracting("problema")
                .isEqualTo(Problema.FORA_DO_HORARIO_DE_FUNCIONAMENTO);
    }

    @Test
    void asRegrasDeReservaValemDepoisDeASalaSerEncontrada() {
        assertThatThrownBy(() -> servico.criar(new CriarReservaRequest(3L,
                "Revisão", SEGUNDA_10H, SEGUNDA_10H.plusHours(1), 11), MARINA))
                .extracting("problema")
                .isEqualTo(Problema.CAPACIDADE_EXCEDIDA);
        assertThat(reservas.listarTodas()).isEmpty();
    }

    /** Um pedido válido para a sala 3, a não ser pelo intervalo. */
    static CriarReservaRequest pedido(OffsetDateTime inicio,
            OffsetDateTime fim) {
        return new CriarReservaRequest(3L, "Revisão", inicio, fim, 4);
    }
}
