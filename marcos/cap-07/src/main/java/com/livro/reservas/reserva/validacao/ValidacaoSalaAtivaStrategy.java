package com.livro.reservas.reserva.validacao;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.livro.reservas.exception.Problema;
import com.livro.reservas.exception.RegraNegocioException;

@Component
@Order(1)
class ValidacaoSalaAtivaStrategy implements RegraValidacaoReserva {

    @Override
    public void validar(DadosValidacaoReserva dados) {               // RN06
        if (!dados.sala().isAtiva()) {
            throw new RegraNegocioException(Problema.SALA_INATIVA,
                    "A sala " + dados.sala().getId() + " está inativa.");
        }
    }
}
