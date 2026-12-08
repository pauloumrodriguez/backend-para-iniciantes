package com.livro.reservas.usuario;

import java.time.ZoneId;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.livro.reservas.exception.ConflitoException;
import com.livro.reservas.exception.Problema;
import com.livro.reservas.exception.RecursoNaoEncontradoException;
import com.livro.reservas.security.JwtService;

@Service
public class AuthService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder senhas;
    private final AuthenticationManager autenticador;
    private final JwtService jwt;
    private final ZoneId fuso;

    AuthService(UsuarioRepository usuarios, PasswordEncoder senhas,
            AuthenticationManager autenticador, JwtService jwt, ZoneId fuso) {
        this.usuarios = usuarios;
        this.senhas = senhas;
        this.autenticador = autenticador;
        this.jwt = jwt;
        this.fuso = fuso;
    }

    @Transactional
    public UsuarioResponse registrar(RegistrarUsuarioRequest pedido) {
        if (usuarios.buscarPorEmail(pedido.email()).isPresent()) {
            throw new ConflitoException(Problema.EMAIL_JA_CADASTRADO,
                    "Já existe uma conta com o e-mail " + pedido.email()
                    + ".");
        }
        Usuario novo = new Usuario(pedido.nome(), pedido.email(),
                senhas.encode(pedido.senha()));           // RN02
        return UsuarioResponse.de(usuarios.save(novo));
    }

    public TokenResponse autenticar(LoginRequest pedido) {
        var autenticado = autenticador.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(
                        pedido.email(), pedido.senha()));
        var usuario = (UserDetailsImpl) autenticado.getPrincipal();
        var emitido = jwt.emitir(usuario.email());
        return new TokenResponse(emitido.token(), "Bearer",
                emitido.expiraEm().atZone(fuso).toOffsetDateTime());
    }

    @Transactional(readOnly = true)
    public UsuarioResponse usuarioAtual(Solicitante solicitante) {
        return usuarios.findById(solicitante.id())
                .map(UsuarioResponse::de)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Usuário " + solicitante.id() + " não encontrado."));
    }
}
