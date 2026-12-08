package com.livro.reservas;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import com.livro.reservas.testes.TesteDeIntegracao;

/** O que o ddl-auto: validate não vê, conferido no catálogo. */
@TesteDeIntegracao
class EsquemaDoBancoTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void todoInstanteTemFuso() {
        List<String> semFuso = jdbc.queryForList("""
                SELECT table_name || '.' || column_name
                  FROM information_schema.columns
                 WHERE table_schema = 'public'
                   AND table_name <> 'flyway_schema_history'
                   AND data_type = 'timestamp without time zone'
                """, String.class);

        assertThat(semFuso).as("colunas de instante sem fuso").isEmpty();
    }

    @Test
    void indiceParcialMantemOStatusLiteral() {
        String definicao = jdbc.queryForObject("""
                SELECT indexdef FROM pg_indexes
                 WHERE indexname = 'idx_reservas_sala_periodo'
                """, String.class);

        assertThat(definicao)
                .contains("(sala_id, fim, inicio)")
                .contains("WHERE ((status)::text = 'CONFIRMADA'::text)");
    }

    @Test
    void tresMigrationsAplicadasComSucesso() {
        List<String> versoes = jdbc.queryForList("""
                SELECT version FROM flyway_schema_history
                 WHERE success ORDER BY installed_rank
                """, String.class);

        assertThat(versoes).containsExactly("1", "2", "3");
    }
}
