package com.livro.reservas.usuario;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;

import com.livro.reservas.testes.CenarioDeTeste;
import com.livro.reservas.testes.ClienteDaApi;
import com.livro.reservas.testes.ClienteDaApi.Resposta;
import com.livro.reservas.testes.Corrida;
import com.livro.reservas.testes.TesteDeIntegracao;

/** RN15: os dois únicos administradores desativam um ao outro. */
@TesteDeIntegracao
class CorridaDeAdministradoresTest {

    static final String DESATIVAR = "{\"ativo\": false}";

    @Autowired CenarioDeTeste cenario;
    @Autowired ClienteDaApi api;

    String admin;
    String bruno;

    @BeforeEach
    void elenco() {
        cenario.elencoDoLivro();
        admin = cenario.tokenDe("admin@empresa.example");
        bruno = cenario.tokenDe("bruno@empresa.example");
    }

    @RepeatedTest(20)
    void sempreSobraUmAdministradorAtivo() throws Exception {
        List<Resposta> r = Corrida.disparar(List.of(
                () -> api.patch(admin, "/api/v1/usuarios/5/status", DESATIVAR),
                () -> api.patch(bruno, "/api/v1/usuarios/1/status",
                        DESATIVAR)));

        assertThat(r).extracting(Resposta::status)
                .containsExactlyInAnyOrder(204, 422);
        assertThat(r).filteredOn(x -> x.status() == 422)
                .extracting(Resposta::tipo)
                .containsExactly("ultimo-administrador-ativo");
        assertThat(cenario.jdbc().queryForObject("""
                SELECT count(*) FROM usuarios
                 WHERE papel = 'ROLE_ADMIN' AND ativo""", Integer.class))
                .isEqualTo(1);
    }
}
