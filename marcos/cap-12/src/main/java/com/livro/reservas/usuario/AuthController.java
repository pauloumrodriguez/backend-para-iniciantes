package com.livro.reservas.usuario;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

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
    UsuarioResponse registrar(
            @Valid @RequestBody RegistrarUsuarioRequest pedido) {
        return auth.registrar(pedido);
    }

    @PostMapping("/login")
    TokenResponse login(@Valid @RequestBody LoginRequest pedido) {
        return auth.autenticar(pedido);
    }

    @GetMapping("/me")
    UsuarioResponse me(@AuthenticationPrincipal UserDetailsImpl usuario) {
        return auth.usuarioAtual(usuario.solicitante());
    }
}
