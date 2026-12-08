package com.livro.reservas.reserva;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

public interface ReservaRepository extends JpaRepository<Reserva, Long>,
        JpaSpecificationExecutor<Reserva> {

    @Override
    @EntityGraph(attributePaths = "sala")
    Page<Reserva> findAll(Specification<Reserva> filtros, Pageable pagina);

    @EntityGraph(attributePaths = "sala")
    @Query("select r from Reserva r where r.usuario.id = :usuarioId")
    Page<Reserva> findByUsuarioId(Long usuarioId, Pageable pagina);

    // RN07: a fórmula canônica, só entre as reservas confirmadas
    @Query("""
            select count(r) > 0 from Reserva r
             where r.sala.id = :salaId
               and r.status =
                   com.livro.reservas.reserva.StatusReserva.CONFIRMADA
               and r.inicio < :fim and r.fim > :inicio
               and (:idReservaEmEdicao is null
                    or r.id <> :idReservaEmEdicao)""")
    boolean existeConflito(Long salaId, Instant inicio, Instant fim,
                           Long idReservaEmEdicao);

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

    @Query("""
            select count(r) > 0 from Reserva r
             where r.usuario.id = :usuarioId
               and r.status =
                   com.livro.reservas.reserva.StatusReserva.CONFIRMADA
               and r.fim > :agora""")
    boolean existePendenteDoUsuario(Long usuarioId, Instant agora);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reserva r where r.id = :id")
    Optional<Reserva> findByIdWithLock(Long id);
}
