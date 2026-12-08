package com.livro.reservas.testes;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.jdbc.core.JdbcTemplate;

import com.livro.reservas.security.JwtService;

/** O elenco do livro, recriado antes de cada teste de integração. */
@TestComponent
public class CenarioDeTeste {

    public static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    /** Senha de todo o elenco; HASH é o BCrypt dela, custo 10. */
    public static final String SENHA = "senha-de-teste-123";
    public static final String HASH =
            "$2b$10$3syHmkIr.ip1uHPL5T6p7.5NPzN2F5KcyQSsEIZ8matJc8saydRSe";

    public static final long ADMIN = 1, MARINA = 2, CARLOS = 3, RAFAEL = 4,
            BRUNO = 5;
    public static final long AROEIRA = 1, BURITI = 2, CEDRO = 3,
            JACARANDA = 4, PEROBA = 5;

    private final JdbcTemplate jdbc;
    private final JwtService jwt;

    CenarioDeTeste(JdbcTemplate jdbc, JwtService jwt) {
        this.jdbc = jdbc;
        this.jwt = jwt;
    }

    /** Usuários 1 a 5, salas 1 a 5 e a reserva 42 de Marina. */
    public void elencoDoLivro() {
        jdbc.execute("TRUNCATE reservas, salas, usuarios RESTART IDENTITY");
        usuario("Administrador", "admin@empresa.example", "ROLE_ADMIN");
        usuario("Marina Souza", "marina@empresa.example", "ROLE_USER");
        usuario("Carlos Mendes", "carlos@empresa.example", "ROLE_USER");
        usuario("Rafael Teixeira", "rafael@empresa.example", "ROLE_USER");
        usuario("Bruno Lima", "bruno@empresa.example", "ROLE_ADMIN");
        sala("Sala Aroeira", 8);
        sala("Sala Buriti", 20);
        sala("Sala Cedro", 10);
        sala("Sala Jacarandá", 6);
        sala("Sala Peroba", 10);
        jdbc.execute("ALTER SEQUENCE reservas_id_seq RESTART WITH 42");
        reserva(MARINA, CEDRO, "Alinhamento com a equipe de Paris",
                "2026-12-07T10:00", "2026-12-07T11:00", 6);
    }

    public long reserva(long usuario, long sala, String titulo, String inicio,
            String fim, int participantes) {
        return jdbc.queryForObject("""
                INSERT INTO reservas (usuario_id, sala_id, titulo,
                    numero_participantes, inicio, fim, status,
                    criado_em, atualizado_em)
                VALUES (?, ?, ?, ?, ?, ?, 'CONFIRMADA', now(), now())
                RETURNING id""", Long.class, usuario, sala, titulo,
                participantes, sp(inicio), sp(fim));
    }

    public String tokenDe(String email) {
        return jwt.emitir(email).token();
    }

    public JdbcTemplate jdbc() {
        return jdbc;
    }

    /** Data-hora de parede em São Paulo, como instante com offset. */
    public static OffsetDateTime sp(String dataHora) {
        return LocalDateTime.parse(dataHora).atZone(SP).toOffsetDateTime();
    }

    private void usuario(String nome, String email, String papel) {
        jdbc.update("""
                INSERT INTO usuarios (nome, email, senha_hash, papel, ativo,
                                      criado_em, atualizado_em)
                VALUES (?, ?, ?, ?, TRUE, now(), now())""",
                nome, email, HASH, papel);
    }

    private void sala(String nome, int capacidade) {
        jdbc.update("""
                INSERT INTO salas (nome, capacidade, localizacao, ativa,
                                   criado_em, atualizado_em)
                VALUES (?, ?, 'Bloco A', TRUE, now(), now())""",
                nome, capacidade);
    }
}
