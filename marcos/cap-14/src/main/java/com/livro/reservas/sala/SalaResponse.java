package com.livro.reservas.sala;

import io.swagger.v3.oas.annotations.media.Schema;

public record SalaResponse(Long id, String nome, int capacidade,
        String localizacao, @Schema(nullable = true) String recursos,
        boolean ativa) {
}
