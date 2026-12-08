package com.livro.reservas.sala;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

interface SalaRepository extends JpaRepository<Sala, Long> {

    // Trava da linha: tempo limite e ordem das travas no Capítulo 8
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sala s where s.id = :id")
    Optional<Sala> findByIdWithLock(Long id);
}
