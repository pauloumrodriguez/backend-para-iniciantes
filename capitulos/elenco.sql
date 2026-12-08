-- O elenco do livro: as pessoas, as salas e a reserva 42 dos exemplos,
-- com os mesmos identificadores. É o que os testes de integração criam
-- (CenarioDeTeste, Capítulo 7), para carregar à mão no banco local, do
-- Capítulo 7 em diante. ATENÇÃO: apaga as reservas, as salas e os usuários.
--
-- Com o contêiner do Capítulo 7 (reservas-db), a partir desta pasta:
--   docker exec -i reservas-db psql -U reservas -d reservas < elenco.sql
-- Com o Compose (Capítulos 15 e 16), dentro de projeto/:
--   docker compose exec -T banco psql -U reservas -d reservas \
--     < ../capitulos/elenco.sql
--
-- Todas as contas têm a senha senha-de-teste-123, só para o banco local.
-- A reserva 42 é da segunda-feira 07/12/2026, como no livro. Depois dessa
-- data, escolha outra segunda-feira futura, passe-a com
-- -v segunda=AAAA-MM-DD e troque as datas nas variáveis dos arquivos .http.

\set ON_ERROR_STOP on
\if :{?segunda}
\else
  \set segunda 2026-12-07
\endif

BEGIN;

TRUNCATE reservas, salas, usuarios RESTART IDENTITY;

-- Usuários 1 a 5. O hash é o BCrypt (custo 10) de senha-de-teste-123.
INSERT INTO usuarios (nome, email, senha_hash, papel, ativo,
                      criado_em, atualizado_em)
SELECT nome, email,
       '$2b$10$3syHmkIr.ip1uHPL5T6p7.5NPzN2F5KcyQSsEIZ8matJc8saydRSe',
       papel, TRUE, now(), now()
FROM (VALUES (1, 'Administrador',   'admin@empresa.example',  'ROLE_ADMIN'),
             (2, 'Marina Souza',    'marina@empresa.example', 'ROLE_USER'),
             (3, 'Carlos Mendes',   'carlos@empresa.example', 'ROLE_USER'),
             (4, 'Rafael Teixeira', 'rafael@empresa.example', 'ROLE_USER'),
             (5, 'Bruno Lima',      'bruno@empresa.example',  'ROLE_ADMIN'))
     AS elenco (ordem, nome, email, papel)
ORDER BY ordem;

-- Salas 1 a 5. A sala 3 é a Cedro.
INSERT INTO salas (nome, capacidade, localizacao, ativa,
                   criado_em, atualizado_em)
SELECT nome, capacidade, 'Bloco A', TRUE, now(), now()
FROM (VALUES (1, 'Sala Aroeira',    8),
             (2, 'Sala Buriti',    20),
             (3, 'Sala Cedro',     10),
             (4, 'Sala Jacarandá',  6),
             (5, 'Sala Peroba',    10))
     AS elenco (ordem, nome, capacidade)
ORDER BY ordem;

-- A reserva 42: Marina, sala 3, segunda-feira das 10h às 11h em São Paulo.
ALTER SEQUENCE reservas_id_seq RESTART WITH 42;
INSERT INTO reservas (usuario_id, sala_id, titulo, numero_participantes,
                      inicio, fim, status, criado_em, atualizado_em)
VALUES (2, 3, 'Alinhamento com a equipe de Paris', 6,
        (:'segunda' || ' 10:00')::timestamp AT TIME ZONE 'America/Sao_Paulo',
        (:'segunda' || ' 11:00')::timestamp AT TIME ZONE 'America/Sao_Paulo',
        'CONFIRMADA', now(), now());

COMMIT;
