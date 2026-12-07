-- Trechos SQL do Capítulo 8, na ordem em que aparecem no livro.

SELECT installed_rank AS rank, version, description,
       checksum, execution_time AS ms, success
  FROM flyway_schema_history
 ORDER BY installed_rank;

SELECT conrelid::regclass AS tabela, conname AS restricao,
       contype AS tipo
  FROM pg_constraint
 WHERE connamespace = 'public'::regnamespace
   AND conrelid <> 'flyway_schema_history'::regclass
 ORDER BY 1, 3, 2;

SELECT tablename AS tabela, indexname AS indice
  FROM pg_indexes
 WHERE schemaname = 'public'
   AND tablename <> 'flyway_schema_history'
 ORDER BY 1, 2;

-- V6__adicionar_andar_em_salas.sql
ALTER TABLE salas ADD COLUMN andar INT;
UPDATE salas SET andar = 0;               -- salas existentes: térreo
ALTER TABLE salas ALTER COLUMN andar SET NOT NULL;
