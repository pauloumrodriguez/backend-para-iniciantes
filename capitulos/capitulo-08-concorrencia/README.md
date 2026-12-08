# Capítulo 8 — Duas Pessoas, Uma Sala

Parte III — A Primeira Fatia Ganha Corpo

## Nesta pasta

- [`consultas.sql`](consultas.sql): os comandos SQL do capítulo, para executar com o psql.
- [`gabarito.md`](gabarito.md): respostas comentadas das perguntas do fim do capítulo e Próximos Passos de Evolução.

## O projeto ao fim do capítulo

O projeto, no estado em que este capítulo o deixa e com os testes passando, está em [`marcos/cap-08/`](../../marcos/cap-08/).

## Arquivos novos

- [`src/main/java/com/livro/reservas/comum/LimiteDeEsperaPorTrava.java`](../../marcos/cap-08/src/main/java/com/livro/reservas/comum/LimiteDeEsperaPorTrava.java)
- [`src/main/resources/db/migration/V4__adicionar_exclusao_sobreposicao_reservas.sql`](../../marcos/cap-08/src/main/resources/db/migration/V4__adicionar_exclusao_sobreposicao_reservas.sql)
- [`src/test/java/com/livro/reservas/reserva/ConcorrenciaDeReservasTest.java`](../../marcos/cap-08/src/test/java/com/livro/reservas/reserva/ConcorrenciaDeReservasTest.java)
- [`src/test/java/com/livro/reservas/reserva/ReservaServiceTest.java`](../../marcos/cap-08/src/test/java/com/livro/reservas/reserva/ReservaServiceTest.java)
- [`src/test/java/com/livro/reservas/testes/Corrida.java`](../../marcos/cap-08/src/test/java/com/livro/reservas/testes/Corrida.java)
- [`src/test/java/com/livro/reservas/testes/SessaoParalela.java`](../../marcos/cap-08/src/test/java/com/livro/reservas/testes/SessaoParalela.java)

## Arquivos alterados

- [`src/main/java/com/livro/reservas/reserva/ReservaService.java`](../../marcos/cap-08/src/main/java/com/livro/reservas/reserva/ReservaService.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/DadosValidacaoReserva.java`](../../marcos/cap-08/src/main/java/com/livro/reservas/reserva/validacao/DadosValidacaoReserva.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/RegraValidacaoReserva.java`](../../marcos/cap-08/src/main/java/com/livro/reservas/reserva/validacao/RegraValidacaoReserva.java)
- [`src/main/java/com/livro/reservas/sala/SalaRepository.java`](../../marcos/cap-08/src/main/java/com/livro/reservas/sala/SalaRepository.java)
- [`src/main/java/com/livro/reservas/sala/SalaService.java`](../../marcos/cap-08/src/main/java/com/livro/reservas/sala/SalaService.java)
- [`src/test/java/com/livro/reservas/EsquemaDoBancoTest.java`](../../marcos/cap-08/src/test/java/com/livro/reservas/EsquemaDoBancoTest.java)

