-- As reservas e a conta que o Capítulo 13 cita pelo número, para carregar
-- depois do elenco (../elenco.sql), com o mesmo -v segunda, se usado:
--   docker exec -i reservas-db psql -U reservas -d reservas < dados.sql
--
-- No livro, "agora" é quinta-feira, 3 de dezembro, 9h. Aqui, as reservas
-- encerrada (38), em andamento (40) e já cancelada (57) são criadas em
-- relação ao instante em que o script roda, para que tenham a mesma fase
-- em qualquer dia. As de Carlos (43, 45 e 47) usam a semana do livro.

\set ON_ERROR_STOP on
\if :{?segunda}
\else
  \set segunda 2026-12-07
\endif

BEGIN;

-- Usuário 6: Helena Prado, sem reservas.
INSERT INTO usuarios (nome, email, senha_hash, papel, ativo,
                      criado_em, atualizado_em)
VALUES ('Helena Prado', 'helena@empresa.example',
        '$2b$10$3syHmkIr.ip1uHPL5T6p7.5NPzN2F5KcyQSsEIZ8matJc8saydRSe',
        'ROLE_USER', TRUE, now(), now());

INSERT INTO reservas (id, usuario_id, sala_id, titulo,
                      numero_participantes, inicio, fim, status,
                      motivo_cancelamento, cancelado_em, cancelado_por_id,
                      criado_em, atualizado_em)
VALUES
  -- 38: de Marina, encerrada (terminou dois dias atrás).
  (38, 2, 1, 'Retrospectiva', 5,
   date_trunc('hour', now()) - interval '2 days 1 hour',
   date_trunc('hour', now()) - interval '2 days',
   'CONFIRMADA', NULL, NULL, NULL, now(), now()),
  -- 40: de Rafael, em andamento (começou há pelo menos meia hora).
  (40, 4, 2, 'Entrevista', 2,
   date_trunc('hour', now()) - interval '30 minutes',
   date_trunc('hour', now()) + interval '90 minutes',
   'CONFIRMADA', NULL, NULL, NULL, now(), now()),
  -- 43: de Carlos, terça-feira, 14h, na Cedro (a do Capítulo 9).
  (43, 3, 3, 'Revisão de sprint', 4,
   ((:'segunda')::date + 1 + time '14:00') AT TIME ZONE 'America/Sao_Paulo',
   ((:'segunda')::date + 1 + time '15:00') AT TIME ZONE 'America/Sao_Paulo',
   'CONFIRMADA', NULL, NULL, NULL, now(), now()),
  -- 45: de Carlos, segunda-feira, das 11h às 12h, na Cedro.
  (45, 3, 3, 'Revisão de sprint', 4,
   ((:'segunda')::date + time '11:00') AT TIME ZONE 'America/Sao_Paulo',
   ((:'segunda')::date + time '12:00') AT TIME ZONE 'America/Sao_Paulo',
   'CONFIRMADA', NULL, NULL, NULL, now(), now()),
  -- 47: de Carlos, terça-feira, 10h, na Peroba; o administrador a cancela.
  (47, 3, 5, 'Treinamento da equipe', 8,
   ((:'segunda')::date + 1 + time '10:00') AT TIME ZONE 'America/Sao_Paulo',
   ((:'segunda')::date + 1 + time '11:00') AT TIME ZONE 'America/Sao_Paulo',
   'CONFIRMADA', NULL, NULL, NULL, now(), now()),
  -- 57: de Rafael, cancelada por ele dois dias atrás.
  (57, 4, 1, 'Visita do fornecedor', 3,
   date_trunc('hour', now()) + interval '5 days',
   date_trunc('hour', now()) + interval '5 days 1 hour',
   'CANCELADA', 'Fornecedor remarcou', now() - interval '2 days', 4,
   now() - interval '3 days', now() - interval '2 days');

SELECT setval('reservas_id_seq', 57);

COMMIT;
