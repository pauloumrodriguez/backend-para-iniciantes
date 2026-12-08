package com.livro.reservas.usuario;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** O usuário como o Spring Security o enxerga: uma foto da conta. */
public record UserDetailsImpl(Long id, String email, String senhaHash,
        PapelUsuario papel, boolean ativo) implements UserDetails {

    static UserDetailsImpl de(Usuario u) {
        return new UserDetailsImpl(u.getId(), u.getEmail(),
                u.getSenhaHash(), u.getPapel(), u.isAtivo());
    }

    public Solicitante solicitante() {
        return new Solicitante(id, papel);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority(papel.name()));
    }

    @Override public String getUsername() { return email; }
    @Override public String getPassword() { return senhaHash; }
    @Override public boolean isEnabled()  { return ativo; }    // RN12

    @Override
    public String toString() {                // nunca o hash nos logs
        return "UserDetailsImpl[id=" + id + ", papel=" + papel + "]";
    }
}
