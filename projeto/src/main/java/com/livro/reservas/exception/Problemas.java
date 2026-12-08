package com.livro.reservas.exception;

import java.net.URI;
import java.util.List;

import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import com.livro.reservas.comum.IdDaRequisicaoFilter;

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
        return comIdDaRequisicao(p);
    }

    /** Acrescenta o requestId do MDC, quando houver (Cap. 16). */
    public static ProblemDetail comIdDaRequisicao(ProblemDetail p) {
        String id = MDC.get(IdDaRequisicaoFilter.CHAVE);
        if (id != null) {
            p.setProperty(IdDaRequisicaoFilter.CHAVE, id);
        }
        return p;
    }

    public static ProblemDetail naoAutenticado() {
        return criar(HttpStatus.UNAUTHORIZED, "nao-autenticado",
                "Não autenticado",
                "Envie um token válido no cabeçalho Authorization.", null);
    }

    public static ProblemDetail usuarioDesativado() {
        return criar(HttpStatus.UNAUTHORIZED, "usuario-desativado",
                "Usuário desativado",
                "A conta está desativada.", "RN12");
    }

    public static ProblemDetail credenciaisInvalidas() {
        return criar(HttpStatus.UNAUTHORIZED, "credenciais-invalidas",
                "Credenciais inválidas",
                "E-mail ou senha incorretos.", null);
    }

    public static ProblemDetail acessoNegado() {
        return criar(HttpStatus.FORBIDDEN, "acesso-negado",
                "Acesso negado",
                "O seu papel não permite esta operação.", null);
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
