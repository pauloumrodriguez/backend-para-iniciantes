package com.livro.reservas.testes;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;

import javax.sql.DataSource;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/**
 * Uma transação aberta fora da aplicação, como a sessão do psql do
 * Capítulo 11: trava linhas, espera e só então confirma ou desfaz.
 */
public class SessaoParalela implements AutoCloseable {

    private final Connection conexao;
    private final JdbcTemplate sql;
    private final JdbcTemplate observador;

    public SessaoParalela(DataSource banco) throws SQLException {
        this.conexao = banco.getConnection();
        this.conexao.setAutoCommit(false);
        this.sql = new JdbcTemplate(
                new SingleConnectionDataSource(conexao, true));
        this.observador = new JdbcTemplate(banco);
    }

    /** Executa um comando dentro da transação desta sessão. */
    public SessaoParalela executar(String comando, Object... args) {
        sql.queryForList(comando, args);
        return this;
    }

    /** Executa um comando sem resultado (INSERT, UPDATE). */
    public SessaoParalela atualizar(String comando, Object... args) {
        sql.update(comando, args);
        return this;
    }

    /** Espera até que n conexões estejam paradas esperando uma trava. */
    public void aguardarEsperando(int n) {
        Instant limite = Instant.now().plus(Duration.ofSeconds(5));
        while (Instant.now().isBefore(limite)) {
            Integer esperando = observador.queryForObject("""
                    SELECT count(*) FROM pg_stat_activity
                     WHERE wait_event_type = 'Lock'
                       AND datname = current_database()""", Integer.class);
            if (esperando != null && esperando >= n) {
                return;
            }
            pausa(20);
        }
        throw new AssertionError("nenhuma espera por trava em 5 s");
    }

    public void confirmar() throws SQLException {
        conexao.commit();
    }

    public void desfazer() throws SQLException {
        conexao.rollback();
    }

    @Override
    public void close() throws SQLException {
        if (!conexao.isClosed()) {
            conexao.rollback();
            conexao.setAutoCommit(true);
            conexao.close();
        }
    }

    private static void pausa(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
