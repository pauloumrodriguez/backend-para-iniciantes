package com.livro.reservas.reserva;

import java.time.OffsetDateTime;

/** O pedido de criação, com os mesmos cinco campos do JSON do Capítulo 1. */
public record CriarReservaRequest(
        Long salaId,
        String titulo,
        OffsetDateTime inicio,
        OffsetDateTime fim,
        int numeroParticipantes) {
}
