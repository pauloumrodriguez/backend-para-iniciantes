package com.livro.reservas.reserva;

import java.time.Instant;

import org.springframework.data.jpa.domain.Specification;

/** Filtros opcionais da listagem administrativa; null = sem filtro. */
final class FiltrosReserva {

    private FiltrosReserva() {
    }

    static Specification<Reserva> daSala(Long salaId) {
        return (r, consulta, cb) -> salaId == null ? null
                : cb.equal(r.get("sala").get("id"), salaId);
    }

    static Specification<Reserva> comStatus(StatusReserva status) {
        return (r, consulta, cb) -> status == null ? null
                : cb.equal(r.get("status"), status);
    }

    /** Reservas que tocam [inicio, fim): a fórmula da RN07. */
    static Specification<Reserva> entre(Instant inicio, Instant fim) {
        return (r, consulta, cb) -> inicio == null ? null
                : cb.and(cb.lessThan(r.get("inicio"), fim),
                         cb.greaterThan(r.get("fim"), inicio));
    }
}
