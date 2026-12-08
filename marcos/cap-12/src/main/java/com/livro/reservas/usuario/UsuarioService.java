package com.livro.reservas.usuario;

import org.springframework.stereotype.Service;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarios;

    UsuarioService(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    /** Referência sem consulta: o dono de uma reserva nova. */
    public Usuario referencia(Long usuarioId) {
        return usuarios.getReferenceById(usuarioId);
    }
}
