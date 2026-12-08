package com.livro.reservas.sala;

public record SalaResponse(Long id, String nome, int capacidade,
        String localizacao, String recursos,
        boolean ativa) {
}
