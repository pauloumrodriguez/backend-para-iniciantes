package com.livro.reservas.reserva;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Component;

import com.livro.reservas.sala.ConsultaOcupacaoSala;

@Component
class ConsultaOcupacaoSalaImpl implements ConsultaOcupacaoSala {

    private final ReservaRepository reservas;
    private final Clock relogio;

    ConsultaOcupacaoSalaImpl(ReservaRepository reservas, Clock relogio) {
        this.reservas = reservas;
        this.relogio = relogio;
    }

    @Override
    public boolean possuiReservasPendentes(Long salaId) {
        return reservas.existePendenteNaSala(salaId, Instant.now(relogio));
    }

    @Override
    public int maiorNumeroParticipantesPendentes(Long salaId) {
        return reservas.maiorNumeroParticipantesPendentes(salaId,
                Instant.now(relogio));
    }
}
