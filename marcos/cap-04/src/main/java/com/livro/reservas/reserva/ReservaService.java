package com.livro.reservas.reserva;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import com.livro.reservas.exception.Problema;
import com.livro.reservas.exception.RecursoNaoEncontradoException;
import com.livro.reservas.exception.RegraNegocioException;
import com.livro.reservas.sala.Sala;
import com.livro.reservas.sala.SalaRepository;
import com.livro.reservas.usuario.Usuario;

public class ReservaService {

    private static final Duration DURACAO_MINIMA = Duration.ofMinutes(30);
    private static final Duration DURACAO_MAXIMA = Duration.ofHours(4);

    private final ReservaRepository reservas;
    private final SalaRepository salas;
    private final Clock relogio;

    public ReservaService(ReservaRepository reservas, SalaRepository salas,
            Clock relogio) {
        this.reservas = reservas;
        this.salas = salas;
        this.relogio = relogio;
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

        Sala sala = salas.buscarPorId(pedido.salaId())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Sala " + pedido.salaId() + " não encontrada."));

        Reserva nova = new Reserva(solicitante, sala, pedido.titulo(),
                inicio, fim, pedido.numeroParticipantes());
        return reservas.salvar(nova);
    }
}
