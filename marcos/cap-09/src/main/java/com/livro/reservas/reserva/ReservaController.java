package com.livro.reservas.reserva;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/reservas")
class ReservaController {

    private final ReservaService reservas;

    ReservaController(ReservaService reservas) {
        this.reservas = reservas;
    }

    @PostMapping
    ResponseEntity<ReservaResponse> criar(
            @Valid @RequestBody CriarReservaRequest pedido,
            @RequestHeader("X-Usuario-Id") Long usuarioId) {
        ReservaResponse criada = reservas.criar(pedido, usuarioId);
        URI endereco = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(criada.id()).toUri();
        return ResponseEntity.created(endereco).body(criada);
    }

    @GetMapping("/{id}")
    ReservaResponse buscar(@PathVariable Long id) {
        return reservas.buscarPorId(id);
    }
}
