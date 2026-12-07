package com.livro.reservas.usuario;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

    private final AuthService auth;

    AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/registrar")
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirements
    @ApiResponse(responseCode = "201", description = "Conta criada")
    @ApiResponse(responseCode = "409",
            description = "RN01 (email-ja-cadastrado)")
    UsuarioResponse registrar(
            @Valid @RequestBody RegistrarUsuarioRequest pedido) {
        return auth.registrar(pedido);
    }

    @PostMapping("/login")
    @SecurityRequirements
    @ApiResponse(responseCode = "200", description = "Token emitido")
    @ApiResponse(responseCode = "401", description = "credenciais-invalidas,"
            + " ou usuario-desativado (RN12) com a senha correta")
    TokenResponse login(@Valid @RequestBody LoginRequest pedido) {
        return auth.autenticar(pedido);
    }

    @GetMapping("/me")
    @ApiResponse(responseCode = "200", description = "Usuário autenticado")
    UsuarioResponse me(@AuthenticationPrincipal UserDetailsImpl usuario) {
        return auth.usuarioAtual(usuario.solicitante());
    }
}
