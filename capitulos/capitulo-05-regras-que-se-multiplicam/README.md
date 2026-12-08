# Capítulo 5 — Quando as Regras se Multiplicam

Parte II — O Coração do Negócio

## Nesta pasta

- [`gabarito.md`](gabarito.md): respostas comentadas das perguntas do fim do capítulo e Próximos Passos de Evolução.

## O projeto ao fim do capítulo

O projeto, no estado em que este capítulo o deixa e com os testes passando, está em [`marcos/cap-05/`](../../marcos/cap-05/). Os dois passos intermediários da refatoração estão em [`marcos/cap-05-passo-1/`](../../marcos/cap-05-passo-1/) e [`marcos/cap-05-passo-2/`](../../marcos/cap-05-passo-2/).

## Arquivos novos

- [`src/main/java/com/livro/reservas/exception/ConflitoException.java`](../../marcos/cap-05/src/main/java/com/livro/reservas/exception/ConflitoException.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/DadosValidacaoReserva.java`](../../marcos/cap-05/src/main/java/com/livro/reservas/reserva/validacao/DadosValidacaoReserva.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/OrdemDasRegrasDeReserva.java`](../../marcos/cap-05/src/main/java/com/livro/reservas/reserva/validacao/OrdemDasRegrasDeReserva.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/RegraValidacaoReserva.java`](../../marcos/cap-05/src/main/java/com/livro/reservas/reserva/validacao/RegraValidacaoReserva.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/ValidacaoCapacidadeSalaStrategy.java`](../../marcos/cap-05/src/main/java/com/livro/reservas/reserva/validacao/ValidacaoCapacidadeSalaStrategy.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/ValidacaoConflitoHorarioStrategy.java`](../../marcos/cap-05/src/main/java/com/livro/reservas/reserva/validacao/ValidacaoConflitoHorarioStrategy.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/ValidacaoSalaAtivaStrategy.java`](../../marcos/cap-05/src/main/java/com/livro/reservas/reserva/validacao/ValidacaoSalaAtivaStrategy.java)
- [`src/main/java/com/livro/reservas/sala/validacao/OrdemDasRegrasDePeriodo.java`](../../marcos/cap-05/src/main/java/com/livro/reservas/sala/validacao/OrdemDasRegrasDePeriodo.java)
- [`src/main/java/com/livro/reservas/sala/validacao/RegraValidacaoPeriodo.java`](../../marcos/cap-05/src/main/java/com/livro/reservas/sala/validacao/RegraValidacaoPeriodo.java)
- [`src/main/java/com/livro/reservas/sala/validacao/ValidacaoDataFuturaStrategy.java`](../../marcos/cap-05/src/main/java/com/livro/reservas/sala/validacao/ValidacaoDataFuturaStrategy.java)
- [`src/main/java/com/livro/reservas/sala/validacao/ValidacaoDuracaoReservaStrategy.java`](../../marcos/cap-05/src/main/java/com/livro/reservas/sala/validacao/ValidacaoDuracaoReservaStrategy.java)
- [`src/main/java/com/livro/reservas/sala/validacao/ValidacaoHorarioFuncionamentoStrategy.java`](../../marcos/cap-05/src/main/java/com/livro/reservas/sala/validacao/ValidacaoHorarioFuncionamentoStrategy.java)
- [`src/test/java/com/livro/reservas/reserva/ConflitoDeHorarioTest.java`](../../marcos/cap-05/src/test/java/com/livro/reservas/reserva/ConflitoDeHorarioTest.java)
- [`src/test/java/com/livro/reservas/reserva/validacao/RegrasDeReservaTest.java`](../../marcos/cap-05/src/test/java/com/livro/reservas/reserva/validacao/RegrasDeReservaTest.java)
- [`src/test/java/com/livro/reservas/reserva/validacao/ValidacaoConflitoHorarioStrategyTest.java`](../../marcos/cap-05/src/test/java/com/livro/reservas/reserva/validacao/ValidacaoConflitoHorarioStrategyTest.java)
- [`src/test/java/com/livro/reservas/sala/validacao/ValidacaoDataFuturaStrategyTest.java`](../../marcos/cap-05/src/test/java/com/livro/reservas/sala/validacao/ValidacaoDataFuturaStrategyTest.java)
- [`src/test/java/com/livro/reservas/sala/validacao/ValidacaoDuracaoReservaStrategyTest.java`](../../marcos/cap-05/src/test/java/com/livro/reservas/sala/validacao/ValidacaoDuracaoReservaStrategyTest.java)
- [`src/test/java/com/livro/reservas/sala/validacao/ValidacaoHorarioFuncionamentoStrategyTest.java`](../../marcos/cap-05/src/test/java/com/livro/reservas/sala/validacao/ValidacaoHorarioFuncionamentoStrategyTest.java)

## Arquivos alterados

- [`src/main/java/com/livro/reservas/exception/Problema.java`](../../marcos/cap-05/src/main/java/com/livro/reservas/exception/Problema.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaRepository.java`](../../marcos/cap-05/src/main/java/com/livro/reservas/reserva/ReservaRepository.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaService.java`](../../marcos/cap-05/src/main/java/com/livro/reservas/reserva/ReservaService.java)
- [`src/main/java/com/livro/reservas/sala/Sala.java`](../../marcos/cap-05/src/main/java/com/livro/reservas/sala/Sala.java)
- [`src/test/java/com/livro/reservas/reserva/ReservaServiceTest.java`](../../marcos/cap-05/src/test/java/com/livro/reservas/reserva/ReservaServiceTest.java)

