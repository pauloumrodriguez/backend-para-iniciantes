-- Trechos SQL do Capítulo 11, na ordem em que aparecem no livro.

SET LOCAL lock_timeout = '3000';   -- em milissegundos

-- V5__adicionar_exclusao_sobreposicao_reservas.sql
-- RN07 também no esquema: duas reservas CONFIRMADA da mesma sala
-- não podem ter intervalos [inicio, fim) que se sobreponham.
CREATE EXTENSION IF NOT EXISTS btree_gist;

ALTER TABLE reservas
    ADD CONSTRAINT ex_reservas_sem_sobreposicao
    EXCLUDE USING gist (
        sala_id                      WITH =,
        tstzrange(inicio, fim, '[)') WITH &&
    ) WHERE (status = 'CONFIRMADA');

UPDATE reservas b
   SET status = 'CANCELADA',
       motivo_cancelamento = 'Duplicidade anterior à V5',
       cancelado_por_id = 1, cancelado_em = now(), atualizado_em = now()
  FROM reservas a
 WHERE a.sala_id = b.sala_id AND a.id < b.id
   AND a.status = 'CONFIRMADA' AND b.status = 'CONFIRMADA'
   AND a.inicio < b.fim AND a.fim > b.inicio
RETURNING b.id;
