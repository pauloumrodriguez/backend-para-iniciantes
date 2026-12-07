package com.livro.reservas.usuario;

public record Solicitante(Long id, PapelUsuario papel) {

    public boolean ehAdministrador() {
        return papel == PapelUsuario.ROLE_ADMIN;
    }
}
