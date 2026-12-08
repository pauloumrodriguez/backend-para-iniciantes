package com.livro.reservas.security;

import java.io.IOException;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.filter.OncePerRequestFilter;

import io.jsonwebtoken.JwtException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Autentica cada requisição pelo token Bearer (RN12). */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Atributo da requisição com o motivo da recusa do token. */
    public static final String FALHA = JwtAuthenticationFilter.class
            .getName() + ".FALHA";

    private static final String PREFIXO = "Bearer ";

    private final JwtService jwt;
    private final UserDetailsService usuarios;

    public JwtAuthenticationFilter(JwtService jwt,
            UserDetailsService usuarios) {
        this.jwt = jwt;
        this.usuarios = usuarios;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao,
            HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        String cabecalho = requisicao.getHeader(HttpHeaders.AUTHORIZATION);
        if (cabecalho == null || !cabecalho.startsWith(PREFIXO)) {
            cadeia.doFilter(requisicao, resposta);   // segue anônima
            return;
        }
        try {
            autenticar(cabecalho.substring(PREFIXO.length()));
        } catch (AuthenticationException e) {
            SecurityContextHolder.clearContext();    // segue anônima,
            requisicao.setAttribute(FALHA, e);       // com o motivo
        }
        cadeia.doFilter(requisicao, resposta);
    }

    private void autenticar(String token) {
        String email;
        try {
            email = jwt.validarEExtrairEmail(token);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BadCredentialsException("token inválido", e);
        }
        UserDetails usuario;
        try {
            usuario = usuarios.loadUserByUsername(email);
        } catch (UsernameNotFoundException e) {
            throw new BadCredentialsException("usuário inexistente", e);
        }
        if (!usuario.isEnabled()) {                  // RN12
            throw new DisabledException("usuário desativado");
        }
        SecurityContext contexto =
                SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        usuario, null, usuario.getAuthorities()));
        SecurityContextHolder.setContext(contexto);
    }
}
