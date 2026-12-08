package com.livro.reservas.reserva;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

/** As reservas já feitas. Provisório: guarda tudo na memória. */
@Repository
public class ReservaRepository {

    private final List<Reserva> reservas = new ArrayList<>();

    public Reserva salvar(Reserva reserva) {
        reservas.add(reserva);
        return reserva;
    }

    public List<Reserva> listarTodas() {
        return List.copyOf(reservas);
    }

    /** Há reserva confirmada da sala que se sobrepõe a [inicio, fim)? */
    public boolean existeConflito(Long salaId, Instant inicio, Instant fim) {
        return reservas.stream().anyMatch(r ->
                r.getSala().getId().equals(salaId)
                && r.getStatus() == StatusReserva.CONFIRMADA
                && r.getInicio().isBefore(fim)
                && r.getFim().isAfter(inicio));
    }
}
