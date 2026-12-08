package com.livro.reservas.sala.validacao;

import java.time.Clock;
import java.time.Instant;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.livro.reservas.exception.Problema;
import com.livro.reservas.exception.RegraNegocioException;

@Component
@Order(1)
class ValidacaoDataFuturaStrategy implements RegraValidacaoPeriodo {

    private final Clock relogio;

    ValidacaoDataFuturaStrategy(Clock relogio) {
        this.relogio = relogio;
    }

    @Override
    public void validar(Instant inicio, Instant fim) {           // RN03
        if (!fim.isAfter(inicio)) {
            throw new RegraNegocioException(Problema.PERIODO_INCONSISTENTE,
                    "O fim deve ser posterior ao início.");
        }
        if (!inicio.isAfter(Instant.now(relogio))) {
            throw new RegraNegocioException(Problema.PERIODO_INCONSISTENTE,
                    "O início deve estar no futuro.");
        }
    }
}
