-- Trechos SQL do Capítulo 10, na ordem em que aparecem no livro.

CREATE INDEX idx_reservas_sala_periodo ON reservas (sala_id, fim, inicio)
    WHERE status = 'CONFIRMADA';
