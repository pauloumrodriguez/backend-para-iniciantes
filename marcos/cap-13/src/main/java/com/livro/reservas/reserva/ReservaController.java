package com.livro.reservas.reserva;

import java.net.URI;
import java.time.LocalDate;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.SortDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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

    @GetMapping("/minhas")
    PaginaResponse<ReservaResponse> minhas(
            @OrdenavelPor({"inicio", "fim"})
            @SortDefault(sort = "inicio", direction = Sort.Direction.DESC)
            Pageable pagina,
            @AuthenticationPrincipal UserDetailsImpl usuario) {
        return reservas.listarMinhas(usuario.solicitante(), pagina);
    }

    @GetMapping("/{id}")
    ReservaResponse buscar(@PathVariable Long id,
            @AuthenticationPrincipal UserDetailsImpl usuario) {
        return reservas.buscarPorId(id, usuario.solicitante());
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    PaginaResponse<ReservaResponse> todas(
            @RequestParam(required = false) Long salaId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @RequestParam(required = false) StatusReserva status,
            @OrdenavelPor({"inicio", "fim"})
            @SortDefault(sort = "inicio", direction = Sort.Direction.DESC)
            Pageable pagina) {
        return reservas.listarTodas(salaId, data, status, pagina);
    }

    @PutMapping("/{id}")
    ReservaResponse reagendar(@PathVariable Long id,
            @Valid @RequestBody AtualizarReservaRequest pedido,
            @AuthenticationPrincipal UserDetailsImpl usuario) {
        return reservas.reagendar(id, pedido, usuario.solicitante());
    }

    @PatchMapping("/{id}/cancelamento")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancelar(@PathVariable Long id,
            @Valid @RequestBody CancelarReservaRequest pedido,
            @AuthenticationPrincipal UserDetailsImpl usuario) {
        reservas.cancelar(id, pedido, usuario.solicitante());
    }
}
