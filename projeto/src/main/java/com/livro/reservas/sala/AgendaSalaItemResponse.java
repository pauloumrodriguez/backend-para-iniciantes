package com.livro.reservas.sala;

import java.time.OffsetDateTime;

/** Um item da agenda: o horário e o título, nunca o dono (RN08). */
public record AgendaSalaItemResponse(OffsetDateTime inicio,
        OffsetDateTime fim, String titulo) {
}
