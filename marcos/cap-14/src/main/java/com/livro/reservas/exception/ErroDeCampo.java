package com.livro.reservas.exception;

/** Um item de "erros" em requisicao-invalida; a ordem dos campos é fixa. */
public record ErroDeCampo(String campo, String mensagem) {
}
