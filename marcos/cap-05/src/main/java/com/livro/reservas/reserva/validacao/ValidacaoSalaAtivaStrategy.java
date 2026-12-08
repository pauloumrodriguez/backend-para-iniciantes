package com.livro.reservas.reserva.validacao;

import com.livro.reservas.exception.Problema;
import com.livro.reservas.exception.RegraNegocioException;

class ValidacaoSalaAtivaStrategy implements RegraValidacaoReserva {

    @Override
    public void validar(DadosValidacaoReserva dados) {               // RN06
        if (!dados.sala().isAtiva()) {
            throw new RegraNegocioException(Problema.SALA_INATIVA,
                    "A sala " + dados.sala().getId() + " está inativa.");
        }
    }
}
