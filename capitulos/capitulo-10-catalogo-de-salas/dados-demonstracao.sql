-- Dados de demonstração do Capítulo 10 (não é migration).
-- As reservas só ganham rota de criação no Capítulo 11.
--
-- Execute uma única vez, no banco de desenvolvimento, depois da seção
-- "Montagem" do requisicoes.http desta pasta, que cria as contas de
-- Marina (2), Carlos (3) e Rafael (4) e as salas de 1 a 5:
--
--   psql -h localhost -U reservas -d reservas -f dados-demonstracao.sql
--
-- O script traz as reservas que os Capítulos 10 e 11 citam pelo número.
-- Os títulos, os horários e os participantes que o livro não informa
-- (os das reservas 38, 43, 44 e 57) são ilustrativos.
BEGIN;
INSERT INTO reservas (id, usuario_id, sala_id, titulo,
                      numero_participantes, inicio, fim, status,
                      motivo_cancelamento, cancelado_em, cancelado_por_id,
                      criado_em, atualizado_em)
VALUES
 -- terça, 01/12: a única confirmada da Jacarandá, já terminada
 (38, 2, 4, 'Conversa de acompanhamento', 2,
  '2026-12-01 15:00-03', '2026-12-01 16:00-03', 'CONFIRMADA',
  NULL, NULL, NULL,
  '2026-11-27 10:00-03', '2026-11-27 10:00-03'),
 -- quinta, 03/12: a reunião de Rafael na Cedro
 (40, 4, 3, 'Planejamento trimestral', 6,
  '2026-12-03 08:30-03', '2026-12-03 10:00-03', 'CONFIRMADA',
  NULL, NULL, NULL,
  '2026-11-27 11:00-03', '2026-11-27 11:00-03'),
 -- segunda, 07/12: o dia do diagrama da Seção 10.4
 (42, 2, 3, 'Alinhamento com a equipe de Paris', 6,
  '2026-12-07 10:00-03', '2026-12-07 11:00-03', 'CONFIRMADA',
  NULL, NULL, NULL,
  '2026-11-30 09:00-03', '2026-11-30 09:00-03'),
 (43, 4, 2, 'Treinamento de integração', 15,
  '2026-12-07 09:00-03', '2026-12-07 10:30-03', 'CONFIRMADA',
  NULL, NULL, NULL,
  '2026-11-30 09:30-03', '2026-11-30 09:30-03'),
 (44, 3, 1, 'Entrevista técnica', 3,
  '2026-12-07 11:00-03', '2026-12-07 12:00-03', 'CONFIRMADA',
  NULL, NULL, NULL,
  '2026-11-30 10:00-03', '2026-11-30 10:00-03'),
 (45, 3, 3, 'Comitê de compras', 10,
  '2026-12-07 14:00-03', '2026-12-07 15:30-03', 'CONFIRMADA',
  NULL, NULL, NULL,
  '2026-11-30 10:30-03', '2026-11-30 10:30-03'),
 (46, 4, 3, 'Retrospectiva do projeto', 8,
  '2026-12-07 16:00-03', '2026-12-07 17:00-03', 'CANCELADA',
  'Retrospectiva adiada para a outra semana', '2026-12-01 09:00-03', 4,
  '2026-11-30 11:00-03', '2026-12-01 09:00-03'),
 -- quarta, 02/12: cancelada por Rafael na terça
 (57, 4, 4, 'Revisão de contrato', 4,
  '2026-12-02 14:00-03', '2026-12-02 15:00-03', 'CANCELADA',
  'Cliente pediu para remarcar', '2026-12-01 16:30-03', 4,
  '2026-12-01 08:00-03', '2026-12-01 16:30-03');
SELECT setval('reservas_id_seq', (SELECT max(id) FROM reservas));
COMMIT;
