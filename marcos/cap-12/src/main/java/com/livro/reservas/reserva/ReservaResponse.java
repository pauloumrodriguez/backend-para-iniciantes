package com.livro.reservas.reserva;

import java.time.OffsetDateTime;

public record ReservaResponse(Long id, Long salaId, String salaNome,
        Long usuarioId, String titulo, OffsetDateTime inicio,
        OffsetDateTime fim, int numeroParticipantes, StatusReserva status,
        String motivoCancelamento,
        OffsetDateTime canceladoEm) {
}
