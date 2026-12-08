package com.livro.reservas.exception;

/** O pedido colide com algo que já existe. */
public class ConflitoException extends ExcecaoDominio {

    public ConflitoException(Problema problema, String detalhe) {
        super(problema, detalhe);
    }
}
