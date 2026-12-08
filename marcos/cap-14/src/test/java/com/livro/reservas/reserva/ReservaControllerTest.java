package com.livro.reservas.reserva;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.livro.reservas.exception.ConflitoException;
import com.livro.reservas.exception.Problema;
import com.livro.reservas.exception.RegraNegocioException;
import com.livro.reservas.security.JwtService;
import com.livro.reservas.testes.TesteDaBordaWeb;
import com.livro.reservas.usuario.PapelUsuario;
import com.livro.reservas.usuario.UserDetailsImpl;

@TesteDaBordaWeb(ReservaController.class)
class ReservaControllerTest {

    static final UserDetailsImpl MARINA = new UserDetailsImpl(2L,
            "marina@empresa.example", "-", PapelUsuario.ROLE_USER, true);

    static final String PEDIDO = """
            {"salaId": 3, "titulo": "Revisão de sprint",
             "inicio": "2026-12-08T14:00:00-03:00",
             "fim": "2026-12-08T15:00:00-03:00",
             "numeroParticipantes": 4}""";

    @Autowired MockMvcTester mvc;
    @Autowired JwtService jwt;
    @MockitoBean ReservaService reservas;
    @MockitoBean UserDetailsService usuarios;

    String marina;

    @BeforeEach
    void autenticar() {
        when(usuarios.loadUserByUsername(MARINA.email())).thenReturn(MARINA);
        marina = "Bearer " + jwt.emitir(MARINA.email()).token();
    }

    @Test
    void criadaResponde201ComLocationAbsoluto() {
        when(reservas.criar(any(), any())).thenReturn(reserva(43L));

        assertThat(mvc.post().uri("/api/v1/reservas")
                .header("Authorization", marina)
                .contentType(MediaType.APPLICATION_JSON).content(PEDIDO))
                .hasStatus(201)
                .hasHeader("Location", "http://localhost/api/v1/reservas/43")
                .bodyJson().extractingPath("$.inicio")
                .isEqualTo("2026-12-08T14:00:00-03:00");
    }

    @Test
    void camposInvalidosVoltamOrdenadosPorNome() {
        assertThat(mvc.post().uri("/api/v1/reservas")
                .header("Authorization", marina)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"titulo": " ", "numeroParticipantes": 0}"""))
                .hasStatus(400)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.erros[*].campo").asArray()
                .containsExactly("fim", "inicio", "numeroParticipantes",
                        "salaId", "titulo");
        verifyNoInteractions(reservas);
    }

    @Test
    void campoForaDoContratoERecusado() {
        assertThat(mvc.post().uri("/api/v1/reservas")
                .header("Authorization", marina)
                .contentType(MediaType.APPLICATION_JSON)
                .content(PEDIDO.replace("}", ", \"status\": \"CANCELADA\"}")))
                .hasStatus(400)
                .bodyJson().isLenientlyEqualTo("""
                        {"type": "https://reservas.example/problemas/\
                        requisicao-invalida",
                         "detail": "O campo status não faz parte deste \
                        pedido."}""");
    }

    @Test
    void instanteSemOffsetERecusado() {
        assertThat(mvc.post().uri("/api/v1/reservas")
                .header("Authorization", marina)
                .contentType(MediaType.APPLICATION_JSON)
                .content(PEDIDO.replace("14:00:00-03:00", "14:00:00")))
                .hasStatus(400)
                .bodyJson().extractingPath("$.detail")
                .isEqualTo("O campo inicio deve ser um instante ISO-8601 com"
                        + " offset, como 2026-12-07T10:00:00-03:00.");
    }

    @Test
    void instanteNumericoERecusado() {
        assertThat(mvc.post().uri("/api/v1/reservas")
                .header("Authorization", marina)
                .contentType(MediaType.APPLICATION_JSON)
                .content(PEDIDO.replace("\"2026-12-08T14:00:00-03:00\"",
                        "1796749200")))
                .hasStatus(400)
                .bodyJson().extractingPath("$.detail").asString()
                .startsWith("O campo inicio deve ser um instante ISO-8601");
        verifyNoInteractions(reservas);
    }

    @Test
    void conflitoDoDominioViraProblemDetail409() {
        when(reservas.criar(any(), any())).thenThrow(new ConflitoException(
                Problema.CONFLITO_DE_HORARIO, "A Sala Cedro já está reservada"
                        + " de 14:00 a 15:00."));

        assertThat(mvc.post().uri("/api/v1/reservas")
                .header("Authorization", marina)
                .contentType(MediaType.APPLICATION_JSON).content(PEDIDO))
                .hasStatus(409)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isLenientlyEqualTo("""
                        {"type": "https://reservas.example/problemas/\
                        conflito-de-horario",
                         "status": 409, "regra": "RN07",
                         "instance": "/api/v1/reservas"}""");
    }

    @Test
    void regraDeNegocioViraProblemDetail422() {
        when(reservas.criar(any(), any())).thenThrow(new RegraNegocioException(
                Problema.CAPACIDADE_EXCEDIDA, "A Sala Cedro comporta 10."));

        assertThat(mvc.post().uri("/api/v1/reservas")
                .header("Authorization", marina)
                .contentType(MediaType.APPLICATION_JSON).content(PEDIDO))
                .hasStatus(422)
                .bodyJson().isLenientlyEqualTo("""
                        {"type": "https://reservas.example/problemas/\
                        capacidade-excedida", "regra": "RN13"}""");
    }

    @Test
    void semTokenResponde401ComDesafioBearer() {
        assertThat(mvc.post().uri("/api/v1/reservas")
                .contentType(MediaType.APPLICATION_JSON).content(PEDIDO))
                .hasStatus(401)
                .hasHeader("WWW-Authenticate", "Bearer")
                .bodyJson().extractingPath("$.type")
                .isEqualTo(
                        "https://reservas.example/problemas/nao-autenticado");
        verifyNoInteractions(reservas);
    }

    @Test
    void usuarioComumNaListagemGeralRecebe403() {
        assertThat(mvc.get().uri("/api/v1/reservas")
                .header("Authorization", marina))
                .hasStatus(403)
                .bodyJson().isLenientlyEqualTo("""
                        {"type": "https://reservas.example/problemas/\
                        acesso-negado",
                         "instance": "/api/v1/reservas"}""");
    }

    static ReservaResponse reserva(Long id) {
        OffsetDateTime inicio = OffsetDateTime.parse(
                "2026-12-08T14:00:00-03:00");
        return new ReservaResponse(id, 3L, "Sala Cedro", 2L,
                "Revisão de sprint", inicio, inicio.plusHours(1), 4,
                StatusReserva.CONFIRMADA, null, null);
    }
}
