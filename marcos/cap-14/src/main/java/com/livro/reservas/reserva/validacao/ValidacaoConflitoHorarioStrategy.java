package com.livro.reservas.reserva.validacao;

import java.time.ZoneId;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.livro.reservas.exception.ConflitoException;
import com.livro.reservas.exception.Problema;
import com.livro.reservas.reserva.ReservaRepository;

@Component
@Order(3)
class ValidacaoConflitoHorarioStrategy implements RegraValidacaoReserva {

    private final ReservaRepository reservas;
    private final ZoneId fuso;

    ValidacaoConflitoHorarioStrategy(ReservaRepository reservas, ZoneId fuso) {
        this.reservas = reservas;
        this.fuso = fuso;
    }

    @Override
    public void validar(DadosValidacaoReserva dados) {               // RN07
        if (reservas.existeConflito(dados.sala().getId(), dados.inicio(),
                dados.fim(), dados.idReservaEmEdicao())) {
            throw new ConflitoException(Problema.CONFLITO_DE_HORARIO,
                    "A sala " + dados.sala().getId() + " já possui reserva"
                    + " confirmada que se sobrepõe ao intervalo "
                    + dados.inicio().atZone(fuso).toOffsetDateTime() + " a "
                    + dados.fim().atZone(fuso).toOffsetDateTime() + ".");
        }
    }
}
