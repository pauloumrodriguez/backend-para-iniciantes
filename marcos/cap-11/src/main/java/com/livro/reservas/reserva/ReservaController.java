package com.livro.reservas.reserva;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.livro.reservas.usuario.UserDetailsImpl;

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
            @AuthenticationPrincipal UserDetailsImpl usuario) {
        ReservaResponse criada = reservas.criar(pedido, usuario.solicitante());
        URI endereco = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(criada.id()).toUri();
        return ResponseEntity.created(endereco).body(criada);
    }

    @GetMapping("/{id}")
    ReservaResponse buscar(@PathVariable Long id,
            @AuthenticationPrincipal UserDetailsImpl usuario) {
        return reservas.buscarPorId(id, usuario.solicitante());
    }
}
