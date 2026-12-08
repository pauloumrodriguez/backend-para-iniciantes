package com.livro.reservas.reserva;

import java.util.ArrayList;
import java.util.List;

/** As reservas já feitas. Provisório: guarda tudo na memória. */
public class ReservaRepository {

    private final List<Reserva> reservas = new ArrayList<>();

    public Reserva salvar(Reserva reserva) {
        reservas.add(reserva);
        return reserva;
    }

    public List<Reserva> listarTodas() {
        return List.copyOf(reservas);
    }
}
