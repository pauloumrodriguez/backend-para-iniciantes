package com.livro.reservas.sala;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

interface SalaRepository extends JpaRepository<Sala, Long> {

    // GET /salas (o serviço troca a capacidade mínima ausente por 1)
    Page<Sala> findByAtivaTrueAndCapacidadeGreaterThanEqual(
            int capacidadeMinima, Pageable pagina);

    // GET /salas/disponiveis (o serviço descarta as salas ocupadas)
    List<Sala> findByAtivaTrueOrderByNomeAsc();

    // Nome único, no cadastro e na edição (uq_salas_nome protege a corrida)
    boolean existsByNome(String nome);
    boolean existsByNomeAndIdNot(String nome, Long id);

    // Trava da linha: tempo limite e ordem das travas no Capítulo 11
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sala s where s.id = :id")
    Optional<Sala> findByIdWithLock(Long id);
}
