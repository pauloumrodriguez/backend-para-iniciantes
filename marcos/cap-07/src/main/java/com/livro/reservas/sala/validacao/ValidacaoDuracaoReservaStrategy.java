package com.livro.reservas.sala.validacao;

import java.time.Duration;
import java.time.Instant;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.livro.reservas.exception.Problema;
import com.livro.reservas.exception.RegraNegocioException;

@Component
@Order(2)
class ValidacaoDuracaoReservaStrategy implements RegraValidacaoPeriodo {

    private static final Duration MINIMA = Duration.ofMinutes(30);
    private static final Duration MAXIMA = Duration.ofHours(4);

    @Override
    public void validar(Instant inicio, Instant fim) {           // RN04
        Duration duracao = Duration.between(inicio, fim);
        if (duracao.compareTo(MINIMA) < 0 || duracao.compareTo(MAXIMA) > 0) {
            throw new RegraNegocioException(
                    Problema.DURACAO_FORA_DOS_LIMITES,
                    "A reserva deve durar entre 30 minutos e 4 horas.");
        }
    }
}
