package com.livro.reservas.exception;

public class AcessoNegadoException extends ExcecaoDominio {

    public AcessoNegadoException(String detalhe) {
        super(Problema.RESERVA_DE_OUTRO_USUARIO, detalhe);
    }
}
