package com.livro.reservas.usuario;

import org.springframework.stereotype.Service;

import com.livro.reservas.exception.RecursoNaoEncontradoException;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarios;

    UsuarioService(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    /** Quem pede a reserva. Provisório: o id chega de quem chama. */
    public Usuario buscar(Long usuarioId) {
        return usuarios.findById(usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Usuário " + usuarioId + " não encontrado."));
    }
}
