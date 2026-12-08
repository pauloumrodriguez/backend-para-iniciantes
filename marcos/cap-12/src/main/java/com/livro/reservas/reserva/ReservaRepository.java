package com.livro.reservas.reserva;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ReservaRepository extends JpaRepository<Reserva, Long> {

    // RN07: a fórmula canônica, só entre as reservas confirmadas
    @Query("""
            select count(r) > 0 from Reserva r
             where r.sala.id = :salaId
               and r.status =
                   com.livro.reservas.reserva.StatusReserva.CONFIRMADA
               and r.inicio < :fim and r.fim > :inicio""")
    boolean existeConflito(Long salaId, Instant inicio, Instant fim);

    @Query("""
            select s.id from Sala s
             where exists (
                   select 1 from Reserva r
                    where r.sala = s
                      and r.status =
                          com.livro.reservas.reserva.StatusReserva.CONFIRMADA
                      and r.inicio < :fim and r.fim > :inicio)""")
    Set<Long> idsDeSalasOcupadasEntre(Instant inicio, Instant fim);

    @Query("""
            select r from Reserva r
             where r.sala.id = :salaId
               and r.status =
                   com.livro.reservas.reserva.StatusReserva.CONFIRMADA
               and r.inicio < :fim and r.fim > :inicio
             order by r.inicio""")
    List<Reserva> confirmadasDaSalaEntre(Long salaId, Instant inicio,
                                         Instant fim);

    @Query("""
            select count(r) > 0 from Reserva r
             where r.sala.id = :salaId
               and r.status =
                   com.livro.reservas.reserva.StatusReserva.CONFIRMADA
               and r.fim > :agora""")
    boolean existePendenteNaSala(Long salaId, Instant agora);

    @Query("""
            select coalesce(max(r.numeroParticipantes), 0) from Reserva r
             where r.sala.id = :salaId
               and r.status =
                   com.livro.reservas.reserva.StatusReserva.CONFIRMADA
               and r.fim > :agora""")
    int maiorNumeroParticipantesPendentes(Long salaId, Instant agora);
}
