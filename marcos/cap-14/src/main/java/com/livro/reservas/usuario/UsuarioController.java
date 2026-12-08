package com.livro.reservas.usuario;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/usuarios")
class UsuarioController {

    private final UsuarioService usuarios;

    UsuarioController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @ApiResponse(responseCode = "204", description = "Status alterado")
    @ApiResponse(responseCode = "403", description = "Exige ROLE_ADMIN")
    @ApiResponse(responseCode = "404", description = "Usuário inexistente")
    @ApiResponse(responseCode = "409",
            description = "RN15 (usuario-com-reservas-pendentes)")
    @ApiResponse(responseCode = "422", description = "RN15 (autodesativacao,"
            + " ultimo-administrador-ativo)")
    void alterarStatus(@PathVariable Long id,
            @Valid @RequestBody AlterarStatusUsuarioRequest pedido,
            @AuthenticationPrincipal UserDetailsImpl usuario) {
        usuarios.alterarStatus(id, pedido, usuario.solicitante());
    }
}
