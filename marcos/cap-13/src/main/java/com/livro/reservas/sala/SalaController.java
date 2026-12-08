package com.livro.reservas.sala;

import java.net.URI;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.SortDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.livro.reservas.comum.OrdenavelPor;
import com.livro.reservas.comum.PaginaResponse;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

@RestController
@RequestMapping("/api/v1/salas")
class SalaController {

    private final SalaService salas;

    SalaController(SalaService salas) {
        this.salas = salas;
    }

    @GetMapping
    PaginaResponse<SalaResponse> listar(
            @RequestParam(required = false) @Positive Integer capacidadeMinima,
            @OrdenavelPor({"nome", "capacidade"})
            @SortDefault("nome") Pageable pagina) {
        return salas.listarAtivas(capacidadeMinima, pagina);
    }

    @GetMapping("/{id}")
    SalaResponse buscar(@PathVariable Long id) {
        return salas.buscarPorId(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    ResponseEntity<SalaResponse> cadastrar(
            @Valid @RequestBody CriarSalaRequest pedido) {
        SalaResponse criada = salas.cadastrar(pedido);
        URI endereco = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(criada.id()).toUri();
        return ResponseEntity.created(endereco).body(criada);
    }

    @GetMapping("/disponiveis")
    List<SalaResponse> disponiveis(
            @RequestParam @DateTimeFormat(iso = ISO.DATE_TIME)
            OffsetDateTime inicio,
            @RequestParam @DateTimeFormat(iso = ISO.DATE_TIME)
            OffsetDateTime fim) {
        return salas.listarDisponiveis(inicio, fim);
    }

    @GetMapping("/{id}/reservas")
    List<AgendaSalaItemResponse> agenda(@PathVariable Long id,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate data) {
        return salas.agenda(id, data);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    SalaResponse atualizar(@PathVariable Long id,
            @Valid @RequestBody AtualizarSalaRequest pedido) {
        return salas.atualizar(id, pedido);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void alterarStatus(@PathVariable Long id,
            @Valid @RequestBody AlterarStatusSalaRequest pedido) {
        salas.alterarStatus(id, pedido);
    }
}
