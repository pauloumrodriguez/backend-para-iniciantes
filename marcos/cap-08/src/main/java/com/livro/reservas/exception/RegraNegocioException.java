package com.livro.reservas.exception;

/** O pedido é bem formado, mas viola uma regra de negócio. */
public class RegraNegocioException extends ExcecaoDominio {

    public RegraNegocioException(Problema problema, String detalhe) {
        super(problema, detalhe);
    }
}
