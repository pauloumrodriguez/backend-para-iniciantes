package com.livro.reservas.reserva;

import java.time.OffsetDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

public record ReservaResponse(Long id, Long salaId, String salaNome,
        Long usuarioId, String titulo, OffsetDateTime inicio,
        OffsetDateTime fim, int numeroParticipantes, StatusReserva status,
        @Schema(nullable = true) String motivoCancelamento,
        @Schema(nullable = true) OffsetDateTime canceladoEm) {
}
