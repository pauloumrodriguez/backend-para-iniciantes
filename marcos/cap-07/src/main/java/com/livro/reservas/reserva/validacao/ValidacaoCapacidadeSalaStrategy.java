package com.livro.reservas.reserva.validacao;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.livro.reservas.exception.Problema;
import com.livro.reservas.exception.RegraNegocioException;

@Component
@Order(2)
class ValidacaoCapacidadeSalaStrategy implements RegraValidacaoReserva {

    @Override
    public void validar(DadosValidacaoReserva dados) {               // RN13
        int capacidade = dados.sala().getCapacidade();
        if (dados.numeroParticipantes() > capacidade) {
            throw new RegraNegocioException(Problema.CAPACIDADE_EXCEDIDA,
                    "A sala " + dados.sala().getId() + " comporta "
                    + capacidade + " pessoas; o pedido tem "
                    + dados.numeroParticipantes() + ".");
        }
    }
}
