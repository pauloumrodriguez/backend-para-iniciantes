package com.livro.reservas.security;

import java.io.IOException;
import java.net.URI;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.livro.reservas.exception.Problemas;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** 401 escrito pelos filtros, no mesmo formato do handler. */
@Component
public class ProblemDetailAuthenticationEntryPoint
        implements AuthenticationEntryPoint {

    private final ObjectMapper json;

    ProblemDetailAuthenticationEntryPoint(ObjectMapper json) {
        this.json = json;
    }

    @Override
    public void commence(HttpServletRequest requisicao,
            HttpServletResponse resposta, AuthenticationException e)
            throws IOException {
        Object falha = requisicao.getAttribute(JwtAuthenticationFilter.FALHA);
        ProblemDetail problema = falha instanceof DisabledException
                ? Problemas.usuarioDesativado()
                : Problemas.naoAutenticado();
        problema.setInstance(URI.create(requisicao.getRequestURI()));
        resposta.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        resposta.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        json.writeValue(resposta.getOutputStream(), problema);
    }
}
