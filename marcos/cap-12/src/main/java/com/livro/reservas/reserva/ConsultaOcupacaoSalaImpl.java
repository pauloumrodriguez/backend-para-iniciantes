package com.livro.reservas.reserva;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.livro.reservas.sala.ConsultaOcupacaoSala;
import com.livro.reservas.sala.PeriodoOcupado;

@Component
class ConsultaOcupacaoSalaImpl implements ConsultaOcupacaoSala {

    private final ReservaRepository reservas;
    private final Clock relogio;

    ConsultaOcupacaoSalaImpl(ReservaRepository reservas, Clock relogio) {
        this.reservas = reservas;
        this.relogio = relogio;
    }

    @Override
    public Set<Long> salasOcupadasEntre(Instant inicio, Instant fim) {
        return reservas.idsDeSalasOcupadasEntre(inicio, fim);
    }

    @Override
    public List<PeriodoOcupado> periodosOcupados(Long salaId, Instant inicio,
            Instant fim) {
        return reservas.confirmadasDaSalaEntre(salaId, inicio, fim).stream()
                .map(r -> new PeriodoOcupado(r.getInicio(), r.getFim(),
                        r.getTitulo()))
                .toList();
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
