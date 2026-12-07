package com.livro.reservas.exception;

import java.net.URI;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Hidden;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;

/** Responde o /error do contêiner: falhas que nasceram fora do MVC. */
@Hidden                     // fora do OpenAPI: /error não é rota da API
@RestController
class ErroForaDoMvcController implements ErrorController {

    private static final Logger log =
            LoggerFactory.getLogger(ErroForaDoMvcController.class);

    @RequestMapping("/error")
    ResponseEntity<ProblemDetail> erro(HttpServletRequest req) {
        Object codigo = req.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int status = codigo instanceof Integer c ? c : 500;
        ProblemDetail corpo;
        if (status >= 500) {
            Object causa = req.getAttribute(RequestDispatcher.ERROR_EXCEPTION);
            log.error("Falha fora do Spring MVC", (Throwable) causa);
            corpo = Problemas.erroInterno();
        } else {
            corpo = Problemas.comIdDaRequisicao(
                    ProblemDetail.forStatus(status));
        }
        Object caminho = req.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        if (caminho != null) {
            corpo.setInstance(URI.create(caminho.toString()));
        }
        return ResponseEntity.status(HttpStatus.valueOf(corpo.getStatus()))
                .contentType(MediaType.APPLICATION_PROBLEM_JSON).body(corpo);
    }
}
