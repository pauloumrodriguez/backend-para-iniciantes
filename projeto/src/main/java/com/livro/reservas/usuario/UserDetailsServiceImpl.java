package com.livro.reservas.usuario;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class UserDetailsServiceImpl implements UserDetailsService {

    private final UsuarioRepository usuarios;

    UserDetailsServiceImpl(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        return usuarios.buscarPorEmail(email)
                .map(UserDetailsImpl::de)
                .orElseThrow(() ->
                        new UsernameNotFoundException("e-mail desconhecido"));
    }
}
