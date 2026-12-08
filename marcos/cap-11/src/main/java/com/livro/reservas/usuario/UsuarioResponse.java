package com.livro.reservas.usuario;

public record UsuarioResponse(Long id, String nome, String email,
                              PapelUsuario papel) {
    static UsuarioResponse de(Usuario u) {
        return new UsuarioResponse(u.getId(), u.getNome(), u.getEmail(),
                u.getPapel());
    }
}
