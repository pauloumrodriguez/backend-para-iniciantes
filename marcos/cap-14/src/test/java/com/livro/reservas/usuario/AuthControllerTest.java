package com.livro.reservas.usuario;

import static com.livro.reservas.testes.CenarioDeTeste.HASH;
import static com.livro.reservas.testes.CenarioDeTeste.SENHA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.livro.reservas.testes.TesteDaBordaWeb;

/** O AuthService é real: o que se testa é a ordem das verificações. */
@TesteDaBordaWeb(AuthController.class)
@Import(AuthService.class)
class AuthControllerTest {

    static final UserDetailsImpl CARLOS_DESATIVADO = new UserDetailsImpl(3L,
            "carlos@empresa.example", HASH, PapelUsuario.ROLE_USER, false);

    @Autowired MockMvcTester mvc;
    @MockitoBean UserDetailsService usuarios;
    @MockitoBean UsuarioRepository repositorio;

    @Test
    void contaDesativadaComSenhaErradaNaoRevelaOEstado() {
        when(usuarios.loadUserByUsername("carlos@empresa.example"))
                .thenReturn(CARLOS_DESATIVADO);

        assertThat(login("carlos@empresa.example", "palpite-errado"))
                .hasStatus(401)
                .hasHeader("WWW-Authenticate", "Bearer")
                .bodyJson().extractingPath("$.type").isEqualTo(
                        "https://reservas.example/problemas/"
                                + "credenciais-invalidas");
    }

    @Test
    void contaDesativadaComSenhaCertaRecebeRN12() {
        when(usuarios.loadUserByUsername("carlos@empresa.example"))
                .thenReturn(CARLOS_DESATIVADO);

        assertThat(login("carlos@empresa.example", SENHA))
                .hasStatus(401)
                .hasHeader("WWW-Authenticate", "Bearer")
                .bodyJson().isLenientlyEqualTo("""
                        {"type": "https://reservas.example/problemas/\
                        usuario-desativado", "regra": "RN12"}""");
    }

    @Test
    void contaAtivaRecebeTokenQueExpiraEmDuasHoras() {
        when(usuarios.loadUserByUsername("marina@empresa.example"))
                .thenReturn(new UserDetailsImpl(2L, "marina@empresa.example",
                        HASH, PapelUsuario.ROLE_USER, true));

        assertThat(login("marina@empresa.example", SENHA))
                .hasStatus(200)
                .bodyJson().extractingPath("$.expiraEm")
                .isEqualTo("2026-12-03T11:00:00-03:00");
    }

    private MockMvcTester.MockMvcRequestBuilder login(String email,
            String senha) {
        return mvc.post().uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"%s\", \"senha\": \"%s\"}"
                        .formatted(email, senha));
    }
}
