package com.livro.reservas.sala;

import jakarta.validation.constraints.NotNull;

public record AlterarStatusSalaRequest(@NotNull Boolean ativa) {
}
