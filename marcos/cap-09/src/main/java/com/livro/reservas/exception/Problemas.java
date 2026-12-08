package com.livro.reservas.exception;

import java.net.URI;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/** Fábrica dos ProblemDetail do catálogo (Capítulo 9). */
public final class Problemas {

    public static final String BASE = "https://reservas.example/problemas/";

    private Problemas() { }

    public static ProblemDetail criar(HttpStatus status, String slug,
            String titulo, String detalhe, String regra) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(status, detalhe);
        p.setType(URI.create(BASE + slug));
        p.setTitle(titulo);
        if (regra != null) {
            p.setProperty("regra", regra);     // ausente quando não há regra
        }
        return p;
    }

    public static ProblemDetail requisicaoInvalida(List<ErroDeCampo> erros) {
        ProblemDetail p = criar(HttpStatus.BAD_REQUEST, "requisicao-invalida",
                "Requisição inválida",
                "Um ou mais campos são inválidos.", null);
        p.setProperty("erros", erros);
        return p;
    }

    public static ProblemDetail requisicaoInvalida(String detalhe) {
        return criar(HttpStatus.BAD_REQUEST, "requisicao-invalida",
                "Requisição inválida", detalhe, null);
    }

    public static ProblemDetail recursoOcupado() {
        return criar(HttpStatus.CONFLICT, "recurso-ocupado",
                "Recurso ocupado",
                "O recurso está ocupado por outra operação; tente novamente.",
                null);
    }

    public static ProblemDetail erroInterno() {
        return criar(HttpStatus.INTERNAL_SERVER_ERROR, "erro-interno",
                "Erro interno",
                "Ocorreu um erro inesperado; a falha foi registrada.", null);
    }
}
