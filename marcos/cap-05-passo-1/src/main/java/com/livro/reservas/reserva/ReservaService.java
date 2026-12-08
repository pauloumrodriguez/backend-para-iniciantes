package com.livro.reservas.reserva;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.TextStyle;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

import com.livro.reservas.exception.ConflitoException;
import com.livro.reservas.exception.Problema;
import com.livro.reservas.exception.RecursoNaoEncontradoException;
import com.livro.reservas.exception.RegraNegocioException;
import com.livro.reservas.sala.Sala;
import com.livro.reservas.sala.SalaRepository;
import com.livro.reservas.usuario.Usuario;

public class ReservaService {

    private static final Duration DURACAO_MINIMA = Duration.ofMinutes(30);
    private static final Duration DURACAO_MAXIMA = Duration.ofHours(4);
    private static final Set<DayOfWeek> DIAS_DE_FUNCIONAMENTO =
            EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY);
    private static final LocalTime ABERTURA = LocalTime.of(8, 0);
    private static final LocalTime FECHAMENTO = LocalTime.of(20, 0);
    private static final Locale PT_BR = Locale.of("pt", "BR");

    private final ReservaRepository reservas;
    private final SalaRepository salas;
    private final Clock relogio;
    private final ZoneId fuso;

    public ReservaService(ReservaRepository reservas, SalaRepository salas,
            Clock relogio, ZoneId fuso) {
        this.reservas = reservas;
        this.salas = salas;
        this.relogio = relogio;
        this.fuso = fuso;
    }

    public Reserva criar(CriarReservaRequest pedido, Usuario solicitante) {
        Instant inicio = pedido.inicio().toInstant();
        Instant fim = pedido.fim().toInstant();

        if (!fim.isAfter(inicio)) {                                  // RN03
            throw new RegraNegocioException(Problema.PERIODO_INCONSISTENTE,
                    "O fim deve ser posterior ao início.");
        }
        if (!inicio.isAfter(Instant.now(relogio))) {
            throw new RegraNegocioException(Problema.PERIODO_INCONSISTENTE,
                    "O início deve estar no futuro.");
        }

        Duration duracao = Duration.between(inicio, fim);            // RN04
        if (duracao.compareTo(DURACAO_MINIMA) < 0
                || duracao.compareTo(DURACAO_MAXIMA) > 0) {
            throw new RegraNegocioException(
                    Problema.DURACAO_FORA_DOS_LIMITES,
                    "A reserva deve durar entre 30 minutos e 4 horas.");
        }

        ZonedDateTime de = inicio.atZone(fuso);                      // RN05
        ZonedDateTime ate = fim.atZone(fuso);
        if (!DIAS_DE_FUNCIONAMENTO.contains(de.getDayOfWeek())) {
            recusar("O dia " + de.toLocalDate() + " ("
                    + de.getDayOfWeek().getDisplayName(TextStyle.FULL, PT_BR)
                    + ") não é dia de funcionamento");
        }
        if (!de.toLocalDate().equals(ate.toLocalDate())) {
            recusar("O intervalo deve começar e terminar no mesmo dia");
        }
        if (de.toLocalTime().isBefore(ABERTURA)) {
            recusar("O intervalo deve começar a partir das " + ABERTURA);
        }
        if (ate.toLocalTime().isAfter(FECHAMENTO)) {
            recusar("O intervalo deve terminar até as " + FECHAMENTO);
        }

        Sala sala = salas.buscarPorId(pedido.salaId())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Sala " + pedido.salaId() + " não encontrada."));

        if (!sala.isAtiva()) {                                       // RN06
            throw new RegraNegocioException(Problema.SALA_INATIVA,
                    "A sala " + sala.getId() + " está inativa.");
        }

        if (pedido.numeroParticipantes() > sala.getCapacidade()) {   // RN13
            throw new RegraNegocioException(Problema.CAPACIDADE_EXCEDIDA,
                    "A sala " + sala.getId() + " comporta "
                    + sala.getCapacidade() + " pessoas; o pedido tem "
                    + pedido.numeroParticipantes() + ".");
        }

        if (reservas.existeConflito(sala.getId(), inicio, fim)) {    // RN07
            throw new ConflitoException(Problema.CONFLITO_DE_HORARIO,
                    "A sala " + sala.getId() + " já possui reserva"
                    + " confirmada que se sobrepõe ao intervalo "
                    + inicio.atZone(fuso).toOffsetDateTime() + " a "
                    + fim.atZone(fuso).toOffsetDateTime() + ".");
        }

        Reserva nova = new Reserva(solicitante, sala, pedido.titulo(),
                inicio, fim, pedido.numeroParticipantes());
        return reservas.salvar(nova);
    }

    private void recusar(String motivo) {
        throw new RegraNegocioException(
                Problema.FORA_DO_HORARIO_DE_FUNCIONAMENTO,
                motivo + " (" + fuso.getId() + ").");
    }
}
