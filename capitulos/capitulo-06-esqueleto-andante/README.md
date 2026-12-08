# Capítulo 6 — O Esqueleto Andante

Parte III — A Primeira Fatia Ganha Corpo

## Nesta pasta

- [`gabarito.md`](gabarito.md): respostas comentadas das perguntas do fim do capítulo e Próximos Passos de Evolução.

## O projeto ao fim do capítulo

O projeto, no estado em que este capítulo o deixa e com os testes passando, está em [`marcos/cap-06/`](../../marcos/cap-06/).

## Arquivos novos

- [`.github/workflows/ci.yml`](../../marcos/cap-06/.github/workflows/ci.yml)
- [`.gitignore`](../../marcos/cap-06/.gitignore)
- [`src/main/java/com/livro/reservas/ReservasApplication.java`](../../marcos/cap-06/src/main/java/com/livro/reservas/ReservasApplication.java)
- [`src/main/java/com/livro/reservas/config/ReservasProperties.java`](../../marcos/cap-06/src/main/java/com/livro/reservas/config/ReservasProperties.java)
- [`src/main/java/com/livro/reservas/config/TempoConfig.java`](../../marcos/cap-06/src/main/java/com/livro/reservas/config/TempoConfig.java)
- [`src/main/java/com/livro/reservas/sala/SalaService.java`](../../marcos/cap-06/src/main/java/com/livro/reservas/sala/SalaService.java)
- [`src/main/resources/application.yml`](../../marcos/cap-06/src/main/resources/application.yml)
- [`src/test/java/com/livro/reservas/testes/RelogioDeTeste.java`](../../marcos/cap-06/src/test/java/com/livro/reservas/testes/RelogioDeTeste.java)
- [`src/test/java/com/livro/reservas/testes/TesteDeIntegracao.java`](../../marcos/cap-06/src/test/java/com/livro/reservas/testes/TesteDeIntegracao.java)

## Arquivos alterados

- [`pom.xml`](../../marcos/cap-06/pom.xml)
- [`src/main/java/com/livro/reservas/reserva/ReservaRepository.java`](../../marcos/cap-06/src/main/java/com/livro/reservas/reserva/ReservaRepository.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaService.java`](../../marcos/cap-06/src/main/java/com/livro/reservas/reserva/ReservaService.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/ValidacaoCapacidadeSalaStrategy.java`](../../marcos/cap-06/src/main/java/com/livro/reservas/reserva/validacao/ValidacaoCapacidadeSalaStrategy.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/ValidacaoConflitoHorarioStrategy.java`](../../marcos/cap-06/src/main/java/com/livro/reservas/reserva/validacao/ValidacaoConflitoHorarioStrategy.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/ValidacaoSalaAtivaStrategy.java`](../../marcos/cap-06/src/main/java/com/livro/reservas/reserva/validacao/ValidacaoSalaAtivaStrategy.java)
- [`src/main/java/com/livro/reservas/sala/SalaRepository.java`](../../marcos/cap-06/src/main/java/com/livro/reservas/sala/SalaRepository.java)
- [`src/main/java/com/livro/reservas/sala/validacao/ValidacaoDataFuturaStrategy.java`](../../marcos/cap-06/src/main/java/com/livro/reservas/sala/validacao/ValidacaoDataFuturaStrategy.java)
- [`src/main/java/com/livro/reservas/sala/validacao/ValidacaoDuracaoReservaStrategy.java`](../../marcos/cap-06/src/main/java/com/livro/reservas/sala/validacao/ValidacaoDuracaoReservaStrategy.java)
- [`src/main/java/com/livro/reservas/sala/validacao/ValidacaoHorarioFuncionamentoStrategy.java`](../../marcos/cap-06/src/main/java/com/livro/reservas/sala/validacao/ValidacaoHorarioFuncionamentoStrategy.java)
- [`src/test/java/com/livro/reservas/reserva/ConflitoDeHorarioTest.java`](../../marcos/cap-06/src/test/java/com/livro/reservas/reserva/ConflitoDeHorarioTest.java)
- [`src/test/java/com/livro/reservas/reserva/ReservaServiceTest.java`](../../marcos/cap-06/src/test/java/com/livro/reservas/reserva/ReservaServiceTest.java)
- [`src/test/java/com/livro/reservas/sala/validacao/ValidacaoHorarioFuncionamentoStrategyTest.java`](../../marcos/cap-06/src/test/java/com/livro/reservas/sala/validacao/ValidacaoHorarioFuncionamentoStrategyTest.java)

## Arquivos que saem

- `src/main/java/com/livro/reservas/reserva/validacao/OrdemDasRegrasDeReserva.java`
- `src/main/java/com/livro/reservas/sala/validacao/OrdemDasRegrasDePeriodo.java`

