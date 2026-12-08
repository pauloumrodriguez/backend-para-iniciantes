package com.livro.reservas.usuario;

import jakarta.validation.constraints.NotNull;

public record AlterarStatusUsuarioRequest(@NotNull Boolean ativo) {
}
