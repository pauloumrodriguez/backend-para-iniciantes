-- Carga e medições do Capítulo 12 (Seção 12.2, "Por que a consulta começa
-- pelas salas"): as duas formas da consulta de ocupação, com 30 salas e
-- cerca de 312 mil reservas.
--
-- Rode em um banco de teste, nunca no banco do dia a dia: a carga apaga
-- as três tabelas. Com a aplicação parada (o PostgreSQL só copia um banco
-- sem conexões abertas), a partir desta pasta:
--   docker exec reservas-db createdb -U reservas -T reservas carga
--   docker exec -i reservas-db psql -U reservas -d carga < consultas.sql
-- Para apagar o banco de teste depois:
--   docker exec reservas-db dropdb -U reservas carga
--
-- Os tempos e o número de páginas variam de máquina para máquina. O que
-- se repete é a proporção: a forma direta lê a tabela inteira, e a forma
-- com exists faz uma visita curta ao índice por sala.

\set ON_ERROR_STOP on

-- 1. A carga: 30 salas, reuniões de uma hora das 8h às 20h, em todos os
--    dias úteis de agosto de 2023 a dezembro de 2026.
TRUNCATE reservas, salas, usuarios RESTART IDENTITY;

INSERT INTO usuarios (nome, email, senha_hash, papel, ativo,
                      criado_em, atualizado_em)
VALUES ('Carga', 'carga@empresa.example',
        '$2b$10$3syHmkIr.ip1uHPL5T6p7.5NPzN2F5KcyQSsEIZ8matJc8saydRSe',
        'ROLE_USER', TRUE, now(), now());

INSERT INTO salas (nome, capacidade, localizacao, ativa,
                   criado_em, atualizado_em)
SELECT 'Sala ' || lpad(n::text, 2, '0'), 10, 'Bloco A', TRUE, now(), now()
FROM generate_series(1, 30) AS n;

INSERT INTO reservas (usuario_id, sala_id, titulo, numero_participantes,
                      inicio, fim, status, criado_em, atualizado_em)
SELECT 1, s.id, 'Reunião', 4,
       (dia + make_interval(hours => hora)) AT TIME ZONE 'America/Sao_Paulo',
       (dia + make_interval(hours => hora + 1))
           AT TIME ZONE 'America/Sao_Paulo',
       'CONFIRMADA', now(), now()
FROM salas AS s,
     generate_series(timestamp '2023-08-10', timestamp '2026-12-04',
                     interval '1 day') AS dia,
     generate_series(8, 19) AS hora
WHERE extract(isodow FROM dia) < 6;

-- Atualiza as estatísticas que o planejador usa para escolher o caminho.
VACUUM ANALYZE reservas;

SELECT count(*) AS reservas FROM reservas;

-- 2. A forma direta: quais salas têm reserva na segunda-feira, das 10h às
--    11h? Não informa a sala, e o índice que começa por sala_id não serve.
EXPLAIN (ANALYZE, BUFFERS)
SELECT DISTINCT r.sala_id
FROM reservas AS r
WHERE r.status = 'CONFIRMADA'
  AND r.inicio < '2026-12-07T11:00:00-03:00'
  AND r.fim > '2026-12-07T10:00:00-03:00';

-- 3. A forma do livro: parte das salas e pergunta, para cada uma, se existe
--    uma reserva no intervalo. É o SQL que o Hibernate gera para a consulta
--    idsDeSalasOcupadasEntre do ReservaRepository.
EXPLAIN (ANALYZE, BUFFERS)
SELECT s.id
FROM salas AS s
WHERE EXISTS (SELECT 1
              FROM reservas AS r
              WHERE r.sala_id = s.id
                AND r.status = 'CONFIRMADA'
                AND r.inicio < '2026-12-07T11:00:00-03:00'
                AND r.fim > '2026-12-07T10:00:00-03:00');
