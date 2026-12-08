package com.livro.reservas.exception;

public class RecursoNaoEncontradoException extends ExcecaoDominio {

    public RecursoNaoEncontradoException(String detalhe) {
        super(Problema.RECURSO_NAO_ENCONTRADO, detalhe);
    }
}
