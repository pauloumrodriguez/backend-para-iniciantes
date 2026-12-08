package com.livro.reservas.sala;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record AtualizarSalaRequest(
        @NotBlank @Size(max = 100) String nome,
        @NotNull @Positive Integer capacidade,
        @NotBlank @Size(max = 200) String localizacao,
        @Size(max = 1000) String recursos) {
}
