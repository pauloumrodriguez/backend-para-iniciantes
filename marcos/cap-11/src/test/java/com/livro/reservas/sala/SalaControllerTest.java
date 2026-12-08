package com.livro.reservas.sala;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.livro.reservas.security.JwtService;
import com.livro.reservas.testes.TesteDaBordaWeb;
import com.livro.reservas.usuario.PapelUsuario;
import com.livro.reservas.usuario.UserDetailsImpl;

@TesteDaBordaWeb(SalaController.class)
class SalaControllerTest {

    static final String IPE = """
            {"nome": "Sala Ipê", "capacidade": 8,
             "localizacao": "Bloco B, 2º andar"}""";

    @Autowired MockMvcTester mvc;
    @Autowired JwtService jwt;
    @MockitoBean SalaService salas;
    @MockitoBean UserDetailsService usuarios;

    String admin;
    String marina;

    @BeforeEach
    void autenticar() {
        when(usuarios.loadUserByUsername("admin@empresa.example")).thenReturn(
                new UserDetailsImpl(1L, "admin@empresa.example", "-",
                        PapelUsuario.ROLE_ADMIN, true));
        when(usuarios.loadUserByUsername("marina@empresa.example")).thenReturn(
                new UserDetailsImpl(2L, "marina@empresa.example", "-",
                        PapelUsuario.ROLE_USER, true));
        admin = "Bearer " + jwt.emitir("admin@empresa.example").token();
        marina = "Bearer " + jwt.emitir("marina@empresa.example").token();
    }

    @Test
    void administradorCadastraERecebeLocation() {
        when(salas.cadastrar(any())).thenReturn(new SalaResponse(31L,
                "Sala Ipê", 8, "Bloco B, 2º andar", null, true));

        assertThat(mvc.post().uri("/api/v1/salas")
                .header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content(IPE))
                .hasStatus(201)
                .hasHeader("Location", "http://localhost/api/v1/salas/31");
    }

    @Test
    void usuarioComumRecebeOMesmo403DaRegraDeUrl() {
        assertThat(mvc.post().uri("/api/v1/salas")
                .header("Authorization", marina)
                .contentType(MediaType.APPLICATION_JSON).content(IPE))
                .hasStatus(403)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isLenientlyEqualTo("""
                        {"type": "https://reservas.example/problemas/\
                        acesso-negado",
                         "instance": "/api/v1/salas"}""");
        verifyNoInteractions(salas);
    }

    /** Caracterização: só o @PreAuthorize protege, e ele vem depois. */
    @Test
    void corpoInvalidoDeUsuarioComumRecebe400AntesDo403() {
        assertThat(mvc.post().uri("/api/v1/salas")
                .header("Authorization", marina)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .hasStatus(400);
    }

    @Test
    void ordenacaoForaDaListaERecusada() {
        assertThat(mvc.get().uri("/api/v1/salas?sort=localizacao")
                .header("Authorization", marina))
                .hasStatus(400)
                .bodyJson().extractingPath("$.erros[0].campo")
                .isEqualTo("sort");
        verifyNoInteractions(salas);
    }
}
