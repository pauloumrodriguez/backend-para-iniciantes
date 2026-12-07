package com.livro.reservas.comum;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Um identificador por requisição: no MDC, na resposta e nos erros. */
public class IdDaRequisicaoFilter extends OncePerRequestFilter {

    public static final String CABECALHO = "X-Request-Id";
    public static final String CHAVE = "requestId";
    private static final Pattern FORMATO =
            Pattern.compile("[A-Za-z0-9-]{1,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest req,
            HttpServletResponse resp, FilterChain cadeia)
            throws ServletException, IOException {
        String id = idDa(req);
        MDC.put(CHAVE, id);
        resp.setHeader(CABECALHO, id);
        try {
            cadeia.doFilter(req, resp);
        } finally {
            MDC.remove(CHAVE);
        }
    }

    /** O do proxy, se bem formado; senão, um novo. O /error reusa o seu. */
    private static String idDa(HttpServletRequest req) {
        if (req.getAttribute(CHAVE) instanceof String id) {
            return id;
        }
        String recebido = req.getHeader(CABECALHO);
        String id = recebido != null && FORMATO.matcher(recebido).matches()
                ? recebido : UUID.randomUUID().toString();
        req.setAttribute(CHAVE, id);
        return id;
    }

    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        return false;
    }
}
