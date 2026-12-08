-- O atalho pelo psql da Seção 8.2 do Capítulo 8: a restrição de exclusão
-- da V4 recusa a sobreposição mesmo quando a gravação não passa pela
-- aplicação nem pela trava.
--
-- Use o banco local com o elenco carregado (../elenco.sql). Tudo acontece
-- dentro de uma transação desfeita no fim, e o banco fica como estava.
--
--   docker exec -i reservas-db psql -U reservas -d reservas < consultas.sql

BEGIN;

-- A reserva existente: sala 3, terça-feira, das 14h às 15h.
INSERT INTO reservas (usuario_id, sala_id, titulo, numero_participantes,
                      inicio, fim, status, criado_em, atualizado_em)
VALUES (3, 3, 'Revisão de sprint', 4,
        '2026-12-08 14:00-03', '2026-12-08 15:00-03',
        'CONFIRMADA', now(), now());

-- Encostada nela, das 15h às 16h: aceita (intervalos semiabertos).
INSERT INTO reservas (usuario_id, sala_id, titulo, numero_participantes,
                      inicio, fim, status, criado_em, atualizado_em)
VALUES (2, 3, 'Encostada', 2,
        '2026-12-08 15:00-03', '2026-12-08 16:00-03',
        'CONFIRMADA', now(), now());

-- Um ponto de retorno, para que o erro seguinte não desfaça as duas acima.
SAVEPOINT antes_do_atalho;

-- Sobreposta, das 14h30 às 15h30: recusada pelo banco.
INSERT INTO reservas (usuario_id, sala_id, titulo, numero_participantes,
                      inicio, fim, status, criado_em, atualizado_em)
VALUES (2, 3, 'Atalho', 2,
        '2026-12-08 14:30-03', '2026-12-08 15:30-03',
        'CONFIRMADA', now(), now());
-- ERROR: conflicting key value violates exclusion constraint
--        "ex_reservas_sem_sobreposicao"

ROLLBACK TO SAVEPOINT antes_do_atalho;

-- A mesma sobreposição, com a primeira reserva cancelada: aceita, porque a
-- restrição só vale entre reservas confirmadas.
UPDATE reservas
   SET status = 'CANCELADA', motivo_cancelamento = 'Exemplo',
       cancelado_em = now(), cancelado_por_id = 1
 WHERE titulo = 'Revisão de sprint' AND sala_id = 3
   AND inicio = '2026-12-08 14:00-03';
DELETE FROM reservas WHERE titulo = 'Encostada';
INSERT INTO reservas (usuario_id, sala_id, titulo, numero_participantes,
                      inicio, fim, status, criado_em, atualizado_em)
VALUES (2, 3, 'Atalho', 2,
        '2026-12-08 14:30-03', '2026-12-08 15:30-03',
        'CONFIRMADA', now(), now());

ROLLBACK;
