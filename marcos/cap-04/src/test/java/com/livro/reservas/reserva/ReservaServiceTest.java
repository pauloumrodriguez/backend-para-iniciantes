package com.livro.reservas.reserva;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.livro.reservas.exception.ExcecaoDominio;
import com.livro.reservas.exception.Problema;
import com.livro.reservas.sala.Sala;
import com.livro.reservas.sala.SalaRepository;
import com.livro.reservas.usuario.Usuario;

class ReservaServiceTest {

    /** Quinta-feira, 03/12/2026, 9h em São Paulo. */
    static final Instant AGORA = Instant.parse("2026-12-03T12:00:00Z");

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
        servico = new ReservaService(reservas, salas,
                Clock.fixed(AGORA, ZoneOffset.UTC));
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
    void aceitaInicioUmSegundoDepoisDeAgora() {
        OffsetDateTime inicio = AGORA.plusSeconds(1).atOffset(ZoneOffset.UTC);

        assertThatCode(() -> servico.criar(pedido(inicio, inicio.plusHours(1)),
                MARINA)).doesNotThrowAnyException();
    }

    @Test
    void recusaInicioExatamenteAgora() {
        OffsetDateTime inicio = AGORA.atOffset(ZoneOffset.UTC);

        assertThatThrownBy(() -> servico.criar(
                pedido(inicio, inicio.plusHours(1)), MARINA))
                .isInstanceOf(ExcecaoDominio.class)
                .extracting("problema")
                .isEqualTo(Problema.PERIODO_INCONSISTENTE);
    }

    @Test
    void recusaFimIgualAoInicio() {
        assertThatThrownBy(() -> servico.criar(
                pedido(SEGUNDA_10H, SEGUNDA_10H), MARINA))
                .isInstanceOf(ExcecaoDominio.class)
                .extracting("problema")
                .isEqualTo(Problema.PERIODO_INCONSISTENTE);
    }

    @ParameterizedTest(name = "{0} é aceita")
    @ValueSource(strings = {"PT30M", "PT1H", "PT4H"})
    void aceitaDuracoesDentroDosLimites(Duration duracao) {
        assertThatCode(() -> servico.criar(
                pedido(SEGUNDA_10H, SEGUNDA_10H.plus(duracao)), MARINA))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0} é recusada")
    @ValueSource(strings = {"PT29M59S", "PT4H0M1S", "PT4H1M"})
    void recusaDuracoesForaDosLimites(Duration duracao) {
        assertThatThrownBy(() -> servico.criar(
                pedido(SEGUNDA_10H, SEGUNDA_10H.plus(duracao)), MARINA))
                .isInstanceOf(ExcecaoDominio.class)
                .extracting("problema")
                .isEqualTo(Problema.DURACAO_FORA_DOS_LIMITES);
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

    /** Um pedido válido para a sala 3, a não ser pelo intervalo. */
    static CriarReservaRequest pedido(OffsetDateTime inicio,
            OffsetDateTime fim) {
        return new CriarReservaRequest(3L, "Revisão", inicio, fim, 4);
    }
}
