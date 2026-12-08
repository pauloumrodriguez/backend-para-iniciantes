# Capítulo 13 — O Ciclo de Vida da Reserva e a Gestão de Contas

Parte IV — Novas Fatias, o Mesmo Laço

## Nesta pasta

- [`dados.sql`](dados.sql): material complementar do capítulo.
- [`requisicoes.http`](requisicoes.http): as requisições do capítulo, prontas para executar, na ordem do livro.
- [`gabarito.md`](gabarito.md): respostas comentadas das perguntas do fim do capítulo e Próximos Passos de Evolução.

## O projeto ao fim do capítulo

O projeto, no estado em que este capítulo o deixa e com os testes passando, está em [`marcos/cap-13/`](../../marcos/cap-13/).

## Arquivos novos

- [`src/main/java/com/livro/reservas/reserva/AtualizarReservaRequest.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/reserva/AtualizarReservaRequest.java)
- [`src/main/java/com/livro/reservas/reserva/CancelarReservaRequest.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/reserva/CancelarReservaRequest.java)
- [`src/main/java/com/livro/reservas/reserva/ConsultaReservasUsuarioImpl.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/reserva/ConsultaReservasUsuarioImpl.java)
- [`src/main/java/com/livro/reservas/reserva/FiltrosReserva.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/reserva/FiltrosReserva.java)
- [`src/main/java/com/livro/reservas/usuario/AlterarStatusUsuarioRequest.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/usuario/AlterarStatusUsuarioRequest.java)
- [`src/main/java/com/livro/reservas/usuario/ConsultaReservasUsuario.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/usuario/ConsultaReservasUsuario.java)
- [`src/main/java/com/livro/reservas/usuario/UsuarioController.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/usuario/UsuarioController.java)
- [`src/test/java/com/livro/reservas/reserva/AtualizacaoPerdidaTest.java`](../../marcos/cap-13/src/test/java/com/livro/reservas/reserva/AtualizacaoPerdidaTest.java)
- [`src/test/java/com/livro/reservas/reserva/ConsultasPorRotaTest.java`](../../marcos/cap-13/src/test/java/com/livro/reservas/reserva/ConsultasPorRotaTest.java)
- [`src/test/java/com/livro/reservas/usuario/CorridaDeAdministradoresTest.java`](../../marcos/cap-13/src/test/java/com/livro/reservas/usuario/CorridaDeAdministradoresTest.java)
- [`src/test/java/com/livro/reservas/usuario/UsuarioServiceTest.java`](../../marcos/cap-13/src/test/java/com/livro/reservas/usuario/UsuarioServiceTest.java)

## Arquivos alterados

- [`src/main/java/com/livro/reservas/config/SecurityConfig.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/config/SecurityConfig.java)
- [`src/main/java/com/livro/reservas/exception/ConflitoException.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/exception/ConflitoException.java)
- [`src/main/java/com/livro/reservas/exception/GlobalExceptionHandler.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/exception/GlobalExceptionHandler.java)
- [`src/main/java/com/livro/reservas/exception/Problema.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/exception/Problema.java)
- [`src/main/java/com/livro/reservas/exception/RegraNegocioException.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/exception/RegraNegocioException.java)
- [`src/main/java/com/livro/reservas/reserva/Reserva.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/reserva/Reserva.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaController.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/reserva/ReservaController.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaRepository.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/reserva/ReservaRepository.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaService.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/reserva/ReservaService.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/DadosValidacaoReserva.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/reserva/validacao/DadosValidacaoReserva.java)
- [`src/main/java/com/livro/reservas/reserva/validacao/ValidacaoConflitoHorarioStrategy.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/reserva/validacao/ValidacaoConflitoHorarioStrategy.java)
- [`src/main/java/com/livro/reservas/usuario/Usuario.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/usuario/Usuario.java)
- [`src/main/java/com/livro/reservas/usuario/UsuarioRepository.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/usuario/UsuarioRepository.java)
- [`src/main/java/com/livro/reservas/usuario/UsuarioService.java`](../../marcos/cap-13/src/main/java/com/livro/reservas/usuario/UsuarioService.java)
- [`src/test/java/com/livro/reservas/reserva/ReservaControllerTest.java`](../../marcos/cap-13/src/test/java/com/livro/reservas/reserva/ReservaControllerTest.java)
- [`src/test/java/com/livro/reservas/reserva/ReservaServiceTest.java`](../../marcos/cap-13/src/test/java/com/livro/reservas/reserva/ReservaServiceTest.java)
- [`src/test/java/com/livro/reservas/reserva/validacao/RegrasDeReservaTest.java`](../../marcos/cap-13/src/test/java/com/livro/reservas/reserva/validacao/RegrasDeReservaTest.java)
- [`src/test/java/com/livro/reservas/reserva/validacao/ValidacaoConflitoHorarioStrategyTest.java`](../../marcos/cap-13/src/test/java/com/livro/reservas/reserva/validacao/ValidacaoConflitoHorarioStrategyTest.java)
- [`src/test/resources/application-teste.yml`](../../marcos/cap-13/src/test/resources/application-teste.yml)

