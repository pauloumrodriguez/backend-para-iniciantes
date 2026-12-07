package com.livro.reservas.reserva;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Component;

import com.livro.reservas.usuario.ConsultaReservasUsuario;

@Component
class ConsultaReservasUsuarioImpl implements ConsultaReservasUsuario {

    private final ReservaRepository reservas;
    private final Clock relogio;

    ConsultaReservasUsuarioImpl(ReservaRepository reservas, Clock relogio) {
        this.reservas = reservas;
        this.relogio = relogio;
    }

    @Override
    public boolean possuiReservasPendentes(Long usuarioId) {
        return reservas.existePendenteDoUsuario(usuarioId,
                Instant.now(relogio));
    }
}
