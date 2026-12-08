package com.livro.reservas.reserva.validacao;

import java.time.ZoneId;
import java.util.List;

import com.livro.reservas.reserva.ReservaRepository;

/** Monta as regras de reserva na ordem em que devem ser avaliadas. */
public final class OrdemDasRegrasDeReserva {

    private OrdemDasRegrasDeReserva() {
    }

    public static List<RegraValidacaoReserva> montar(
            ReservaRepository reservas, ZoneId fuso) {
        return List.of(
                new ValidacaoSalaAtivaStrategy(),                      // RN06
                new ValidacaoCapacidadeSalaStrategy(),                 // RN13
                new ValidacaoConflitoHorarioStrategy(reservas, fuso)); // RN07
    }
}
