package com.livro.reservas.reserva.validacao;

import java.time.Instant;

import com.livro.reservas.sala.Sala;

/** O pedido visto pelas regras de reserva; a sala chega já travada. */
public record DadosValidacaoReserva(Sala sala, Instant inicio, Instant fim,
        int numeroParticipantes, Long idReservaEmEdicao) {
}
