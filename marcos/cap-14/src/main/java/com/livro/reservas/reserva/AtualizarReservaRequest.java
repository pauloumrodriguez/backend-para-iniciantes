package com.livro.reservas.reserva;

import java.time.OffsetDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record AtualizarReservaRequest(        // sem salaId (RN09)
        @NotBlank @Size(max = 200) String titulo,
        @NotNull OffsetDateTime inicio,
        @NotNull OffsetDateTime fim,
        @NotNull @Positive Integer numeroParticipantes) {}
