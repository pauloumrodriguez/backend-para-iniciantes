-- Comandos da Seção 7.2 do Capítulo 7, com as linhas de exemplo, para o
-- psql no banco local (o PostgreSQL do contêiner reservas-db, com o
-- esquema criado pela primeira partida da aplicação).
--
-- ATENÇÃO: apaga as reservas, as salas e os usuários, para que a reserva
-- de exemplo tenha o id 1, como no livro. Depois, se quiser o elenco de
-- volta, carregue ../elenco.sql.
--
--   docker exec -i reservas-db psql -U reservas -d reservas < consultas.sql

-- As linhas de exemplo: uma pessoa, uma sala e a reserva da segunda-feira,
-- 10h em São Paulo.
TRUNCATE reservas, salas, usuarios RESTART IDENTITY;

INSERT INTO usuarios (nome, email, senha_hash, papel, ativo,
                      criado_em, atualizado_em)
VALUES ('Marina Souza', 'marina@empresa.example',
        '$2b$10$3syHmkIr.ip1uHPL5T6p7.5NPzN2F5KcyQSsEIZ8matJc8saydRSe',
        'ROLE_USER', TRUE, now(), now());

INSERT INTO salas (nome, capacidade, localizacao, ativa,
                   criado_em, atualizado_em)
VALUES ('Sala Cedro', 10, 'Bloco A', TRUE, now(), now());

INSERT INTO reservas (usuario_id, sala_id, titulo, numero_participantes,
                      inicio, fim, status, criado_em, atualizado_em)
VALUES (1, 1, 'Alinhamento com a equipe de Paris', 6,
        '2026-12-07T10:00:00-03:00', '2026-12-07T11:00:00-03:00',
        'CONFIRMADA', now(), now());

-- O mesmo instante em três fusos de sessão.
SET TIME ZONE 'America/Sao_Paulo';
SELECT inicio FROM reservas WHERE id = 1;      -- 2026-12-07 10:00:00-03

SET TIME ZONE 'UTC';
SELECT inicio FROM reservas WHERE id = 1;      -- 2026-12-07 13:00:00+00

SET TIME ZONE 'Europe/Paris';
SELECT inicio FROM reservas WHERE id = 1;      -- 2026-12-07 14:00:00+01

-- O dia civil depende do fuso da sessão: às 22h de São Paulo já é o dia
-- seguinte em UTC. Por isso o livro nunca deixa o banco decidir o dia.
SET TIME ZONE 'UTC';
SELECT TIMESTAMPTZ '2026-12-07T22:00:00-03:00'::date;   -- 2026-12-08
SET TIME ZONE 'America/Sao_Paulo';
SELECT TIMESTAMPTZ '2026-12-07T22:00:00-03:00'::date;   -- 2026-12-07

-- As duas tentativas da defesa em profundidade. As duas falham de
-- propósito, e o psql segue para a próxima linha.
INSERT INTO reservas (usuario_id, sala_id, titulo, numero_participantes,
                      inicio, fim, status, criado_em, atualizado_em)
VALUES (1, 99, 'Sala que não existe', 4,
        '2026-12-08T10:00:00-03:00', '2026-12-08T11:00:00-03:00',
        'CONFIRMADA', now(), now());
-- ERROR: ... violates foreign key constraint "fk_reservas_sala"

DELETE FROM salas WHERE id = 1;
-- ERROR: ... violates foreign key constraint "fk_reservas_sala"

-- Um CHECK: o fim antes do início.
INSERT INTO reservas (usuario_id, sala_id, titulo, numero_participantes,
                      inicio, fim, status, criado_em, atualizado_em)
VALUES (1, 1, 'Fim antes do início', 4,
        '2026-12-08T11:00:00-03:00', '2026-12-08T10:00:00-03:00',
        'CONFIRMADA', now(), now());
-- ERROR: ... violates check constraint "ck_reservas_periodo"
