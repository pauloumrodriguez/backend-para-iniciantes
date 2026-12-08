package com.livro.reservas.exception;

/** O pedido cita algo que não existe. */
public class RecursoNaoEncontradoException extends ExcecaoDominio {

    public RecursoNaoEncontradoException(String detalhe) {
        super(Problema.RECURSO_NAO_ENCONTRADO, detalhe);
    }
}
