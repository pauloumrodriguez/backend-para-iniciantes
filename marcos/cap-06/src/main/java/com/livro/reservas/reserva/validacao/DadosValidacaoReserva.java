package com.livro.reservas.reserva.validacao;

import java.time.Instant;

import com.livro.reservas.sala.Sala;

/** O pedido visto pelas regras de reserva, com a sala já localizada. */
public record DadosValidacaoReserva(Sala sala, Instant inicio, Instant fim,
        int numeroParticipantes) {
}
