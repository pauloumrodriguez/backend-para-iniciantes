package com.livro.reservas.reserva;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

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
    static final Usuario RAFAEL =
            new Usuario(4L, "Rafael Teixeira", "rafael@empresa.example");

    ReservaRepository reservas;
    SalaRepository salas;
    ReservaService servico;

    @BeforeEach
    void montar() {
        reservas = new ReservaRepository();
        salas = new SalaRepository();
        salas.salvar(new Sala(3L, "Sala Cedro", 10, "Bloco B, 2º andar",
                "Projetor, videoconferência"));
        salas.salvar(new Sala(4L, "Sala Jacarandá", 6, "Bloco B, 2º andar",
                null));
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

    // ---------- RN03 ----------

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

    // ---------- RN04 ----------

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

    // ---------- RN05 ----------

    @ParameterizedTest(name = "{0} a {1}: aceito")
    @CsvSource({
            "2026-12-07T08:00, 2026-12-07T09:00",   // abre às 8h
            "2026-12-07T19:00, 2026-12-07T20:00",   // fecha às 20h
            "2026-12-11T10:17, 2026-12-11T11:03"})  // sexta, minuto livre
    void aceitaDentroDaJanela(LocalDateTime inicio, LocalDateTime fim) {
        assertThatCode(() -> servico.criar(pedido(emSaoPaulo(inicio),
                emSaoPaulo(fim)), MARINA)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0} a {1}: {2}")
    @CsvSource({
            "2026-12-07T07:59, 2026-12-07T09:00, antes da abertura",
            "2026-12-07T19:30, 2026-12-07T20:01, depois do fechamento",
            "2026-12-12T10:00, 2026-12-12T11:00, sábado",
            "2026-12-13T10:00, 2026-12-13T11:00, domingo",
            "2026-12-07T21:30, 2026-12-08T00:30, dias diferentes"})
    void recusaForaDaJanela(LocalDateTime inicio, LocalDateTime fim,
            String motivo) {
        assertThatThrownBy(() -> servico.criar(pedido(emSaoPaulo(inicio),
                emSaoPaulo(fim)), MARINA))
                .isInstanceOf(ExcecaoDominio.class)
                .extracting("problema")
                .isEqualTo(Problema.FORA_DO_HORARIO_DE_FUNCIONAMENTO);
    }

    @Test
    void pedidoDeParisQueTerminaDepoisDoFechamentoEmSaoPaulo() {
        OffsetDateTime inicio =
                OffsetDateTime.parse("2026-12-07T23:30:00+01:00");

        assertThatThrownBy(() -> servico.criar(
                pedido(inicio, inicio.plusHours(1)), MARINA))
                .hasMessageContaining("até as 20:00 (America/Sao_Paulo)")
                .extracting("problema")
                .isEqualTo(Problema.FORA_DO_HORARIO_DE_FUNCIONAMENTO);
    }

    // ---------- sala, RN06 e RN13 ----------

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
    void salaInativaRecusadaPelaRn06() {
        salas.buscarPorId(4L).orElseThrow().desativar();

        assertThatThrownBy(() -> servico.criar(new CriarReservaRequest(4L,
                "Revisão", SEGUNDA_10H, SEGUNDA_10H.plusHours(1), 4), MARINA))
                .extracting("problema").isEqualTo(Problema.SALA_INATIVA);
    }

    @Test
    void lotacaoNoLimiteAceitaEUmAMaisRecusadaPelaRn13() {
        assertThatCode(() -> servico.criar(new CriarReservaRequest(4L,
                "Revisão", SEGUNDA_10H, SEGUNDA_10H.plusHours(1), 6), MARINA))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> servico.criar(new CriarReservaRequest(4L,
                "Revisão", SEGUNDA_10H.plusHours(2),
                SEGUNDA_10H.plusHours(3), 7), MARINA))
                .extracting("problema")
                .isEqualTo(Problema.CAPACIDADE_EXCEDIDA);
    }

    // ---------- RN07 ----------

    @ParameterizedTest(name = "{0} às {1}: livre")
    @CsvSource({
            "09:00, 10:00",                   // encostada antes
            "11:00, 12:00"})                  // encostada depois
    void intervaloEncostadoNaoConflita(String inicio, String fim) {
        reservaDeMarinaDas10hAs11h();

        assertThatCode(() -> servico.criar(pedido(segunda(inicio),
                segunda(fim)), RAFAEL)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0} às {1}: conflito")
    @CsvSource({
            "10:00, 11:00",                   // idêntica
            "10:30, 11:30",                   // sobreposição parcial
            "09:30, 10:01",                   // um minuto basta
            "10:15, 10:45",                   // dentro da outra
            "09:00, 12:00"})                  // contém a outra
    void intervaloSobrepostoConflita(String inicio, String fim) {
        reservaDeMarinaDas10hAs11h();

        assertThatThrownBy(() -> servico.criar(pedido(segunda(inicio),
                segunda(fim)), RAFAEL))
                .isInstanceOf(ExcecaoDominio.class)
                .extracting("problema")
                .isEqualTo(Problema.CONFLITO_DE_HORARIO);
        assertThat(reservas.listarTodas()).hasSize(1);
    }

    @Test
    void mesmoHorarioEmOutraSalaNaoConflita() {
        reservaDeMarinaDas10hAs11h();

        assertThatCode(() -> servico.criar(new CriarReservaRequest(4L,
                "Entrevista", SEGUNDA_10H, SEGUNDA_10H.plusHours(1), 3),
                RAFAEL)).doesNotThrowAnyException();
    }

    @Test
    void conflitoCitaOIntervaloNoFusoInstitucional() {
        reservaDeMarinaDas10hAs11h();
        OffsetDateTime paris =
                OffsetDateTime.parse("2026-12-07T14:30:00+01:00");

        assertThatThrownBy(() -> servico.criar(
                pedido(paris, paris.plusHours(1)), RAFAEL))
                .hasMessageContaining("2026-12-07T10:30-03:00 a"
                        + " 2026-12-07T11:30-03:00");
    }

    // ---------- a ordem das regras ----------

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

    // ---------- apoio ----------

    void reservaDeMarinaDas10hAs11h() {
        servico.criar(new CriarReservaRequest(3L,
                "Alinhamento com a equipe de Paris", SEGUNDA_10H,
                SEGUNDA_10H.plusHours(1), 6), MARINA);
    }

    /** Um pedido válido para a sala 3, a não ser pelo intervalo. */
    static CriarReservaRequest pedido(OffsetDateTime inicio,
            OffsetDateTime fim) {
        return new CriarReservaRequest(3L, "Revisão", inicio, fim, 4);
    }

    /** Horário de parede em São Paulo, na segunda-feira 07/12/2026. */
    static OffsetDateTime segunda(String hora) {
        return emSaoPaulo(LocalDateTime.parse("2026-12-07T" + hora));
    }

    static OffsetDateTime emSaoPaulo(LocalDateTime horarioDeParede) {
        return horarioDeParede.atZone(SP).toOffsetDateTime();
    }
}
