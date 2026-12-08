package com.livro.reservas.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;

import com.livro.reservas.testes.RelogioDeTeste;
import com.livro.reservas.usuario.PapelUsuario;
import com.livro.reservas.usuario.UserDetailsImpl;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.security.SignatureException;

class JwtAuthenticationFilterTest {

    static final String SEGREDO =
            "c2VncmVkby1kZS10ZXN0ZS1jb20tbWFpcy1kZS0zMi1ieXRlcy0hIQ==";
    static final JwtProperties PROPRIEDADES =
            new JwtProperties(SEGREDO, Duration.ofHours(2));

    final Clock agora = Clock.fixed(RelogioDeTeste.AGORA, ZoneOffset.UTC);
    final JwtService jwt = new JwtService(PROPRIEDADES, agora);
    final UserDetailsService usuarios = mock(UserDetailsService.class);
    final JwtAuthenticationFilter filtro =
            new JwtAuthenticationFilter(jwt, usuarios);

    final MockHttpServletRequest req = new MockHttpServletRequest();
    final MockFilterChain cadeia = new MockFilterChain();

    @AfterEach
    void limpar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void tokenValidoAutenticaComOPapel() throws Exception {
        when(usuarios.loadUserByUsername("marina@empresa.example"))
                .thenReturn(marina(true));
        req.addHeader("Authorization",
                "Bearer " + jwt.emitir("marina@empresa.example").token());

        filtro.doFilter(req, new MockHttpServletResponse(), cadeia);

        assertThat(SecurityContextHolder.getContext().getAuthentication()
                .getAuthorities()).extracting("authority")
                .containsExactly("ROLE_USER");
        assertThat(cadeia.getRequest()).isNotNull();
    }

    @Test
    void tokenEmitidoHaDuasHorasEUmSegundoExpirou() throws Exception {
        Clock antes = Clock.offset(agora, Duration.ofHours(-2).minusSeconds(1));
        String velho = new JwtService(PROPRIEDADES, antes)
                .emitir("marina@empresa.example").token();
        req.addHeader("Authorization", "Bearer " + velho);

        filtro.doFilter(req, new MockHttpServletResponse(), cadeia);

        assertThat(SecurityContextHolder.getContext().getAuthentication())
                .isNull();
        assertThat(req.getAttribute(JwtAuthenticationFilter.FALHA))
                .isInstanceOf(BadCredentialsException.class)
                .extracting("cause")
                .isInstanceOf(ExpiredJwtException.class);
        assertThat(cadeia.getRequest()).as("a cadeia segue").isNotNull();
        verifyNoInteractions(usuarios);
    }

    @Test
    void tokenEmitidoHaExatamenteDuasHorasAindaVale() throws Exception {
        when(usuarios.loadUserByUsername("marina@empresa.example"))
                .thenReturn(marina(true));
        Clock antes = Clock.offset(agora, Duration.ofHours(-2));
        req.addHeader("Authorization", "Bearer " + new JwtService(PROPRIEDADES,
                antes).emitir("marina@empresa.example").token());

        filtro.doFilter(req, new MockHttpServletResponse(), cadeia);

        assertThat(req.getAttribute(JwtAuthenticationFilter.FALHA)).isNull();
    }

    @Test
    void assinaturaDeOutraChaveERecusada() throws Exception {
        var outra = new JwtProperties(SEGREDO.replace('c', 'd'),
                Duration.ofHours(2));
        req.addHeader("Authorization", "Bearer " + new JwtService(outra, agora)
                .emitir("marina@empresa.example").token());

        filtro.doFilter(req, new MockHttpServletResponse(), cadeia);

        assertThat(req.getAttribute(JwtAuthenticationFilter.FALHA))
                .isInstanceOf(BadCredentialsException.class)
                .extracting("cause")
                .isInstanceOf(SignatureException.class);
    }

    @Test
    void contaDesativadaGuardaOMotivoParaOEntryPoint() throws Exception {
        when(usuarios.loadUserByUsername("marina@empresa.example"))
                .thenReturn(marina(false));
        req.addHeader("Authorization",
                "Bearer " + jwt.emitir("marina@empresa.example").token());

        filtro.doFilter(req, new MockHttpServletResponse(), cadeia);

        assertThat(SecurityContextHolder.getContext().getAuthentication())
                .isNull();
        assertThat(req.getAttribute(JwtAuthenticationFilter.FALHA))
                .isInstanceOf(DisabledException.class);
    }

    static UserDetailsImpl marina(boolean ativa) {
        return new UserDetailsImpl(2L, "marina@empresa.example", "-",
                PapelUsuario.ROLE_USER, ativa);
    }
}
