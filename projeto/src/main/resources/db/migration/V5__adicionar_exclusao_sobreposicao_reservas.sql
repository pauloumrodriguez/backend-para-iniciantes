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
