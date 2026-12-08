package com.livro.reservas.reserva;

import static com.livro.reservas.testes.CenarioDeTeste.MARINA;
import static org.assertj.core.api.Assertions.assertThat;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

import com.livro.reservas.testes.CenarioDeTeste;
import com.livro.reservas.testes.ClienteDaApi;
import com.livro.reservas.testes.TesteDeIntegracao;

import jakarta.persistence.EntityManagerFactory;

/** Uma página de 20 não pode custar mais comandos SQL que uma de 5. */
@TesteDeIntegracao
class ConsultasPorRotaTest {

    @Autowired CenarioDeTeste cenario;
    @Autowired ClienteDaApi api;
    @Autowired EntityManagerFactory fabrica;

    Statistics estatisticas;

    @BeforeEach
    void vinteECincoReservasEmVinteECincoSalas() {
        cenario.elencoDoLivro();
        for (int i = 1; i <= 25; i++) {
            long sala = cenario.jdbc().queryForObject("""
                    INSERT INTO salas (nome, capacidade, localizacao, ativa,
                        criado_em, atualizado_em)
                    VALUES (?, 8, 'Bloco C', true, now(), now())
                    RETURNING id""", Long.class, "Sala C-" + i);
            cenario.reserva(MARINA, sala, "Reunião " + i,
                    "2026-12-%02dT14:00".formatted(7 + i % 4),
                    "2026-12-%02dT15:00".formatted(7 + i % 4), 4);
        }
        estatisticas = fabrica.unwrap(SessionFactory.class).getStatistics();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "/api/v1/reservas/minhas, marina@empresa.example",
            "/api/v1/reservas,        admin@empresa.example" })
    void comandosSqlNaoCrescemComAPagina(String rota, String email) {
        String token = cenario.tokenDe(email);

        long pagina5 = comandosSql(token, rota + "?size=5");
        long pagina20 = comandosSql(token, rota + "?size=20");

        assertThat(pagina20).isEqualTo(pagina5);
    }

    private long comandosSql(String token, String uri) {
        estatisticas.clear();
        assertThat(api.get(token, uri).status()).isEqualTo(200);
        return estatisticas.getPrepareStatementCount();
    }
}
