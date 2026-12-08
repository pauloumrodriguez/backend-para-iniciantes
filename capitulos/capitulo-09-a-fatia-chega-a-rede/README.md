# Capítulo 9 — A Fatia Chega à Rede

Parte III — A Primeira Fatia Ganha Corpo

## Nesta pasta

- [`exemplo.graphql`](exemplo.graphql): o esquema GraphQL da alternativa de mercado.
- [`exemplo.proto`](exemplo.proto): o contrato gRPC (Protocol Buffers) da alternativa de mercado.
- [`requisicoes.http`](requisicoes.http): as requisições do capítulo, prontas para executar, na ordem do livro.
- [`gabarito.md`](gabarito.md): respostas comentadas das perguntas do fim do capítulo e Próximos Passos de Evolução.

## O projeto ao fim do capítulo

O projeto, no estado em que este capítulo o deixa e com os testes passando, está em [`marcos/cap-09/`](../../marcos/cap-09/).

## Arquivos novos

- [`src/main/java/com/livro/reservas/config/JacksonConfig.java`](../../marcos/cap-09/src/main/java/com/livro/reservas/config/JacksonConfig.java)
- [`src/main/java/com/livro/reservas/exception/ErroDeCampo.java`](../../marcos/cap-09/src/main/java/com/livro/reservas/exception/ErroDeCampo.java)
- [`src/main/java/com/livro/reservas/exception/ErroForaDoMvcController.java`](../../marcos/cap-09/src/main/java/com/livro/reservas/exception/ErroForaDoMvcController.java)
- [`src/main/java/com/livro/reservas/exception/GlobalExceptionHandler.java`](../../marcos/cap-09/src/main/java/com/livro/reservas/exception/GlobalExceptionHandler.java)
- [`src/main/java/com/livro/reservas/exception/Problemas.java`](../../marcos/cap-09/src/main/java/com/livro/reservas/exception/Problemas.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaController.java`](../../marcos/cap-09/src/main/java/com/livro/reservas/reserva/ReservaController.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaResponse.java`](../../marcos/cap-09/src/main/java/com/livro/reservas/reserva/ReservaResponse.java)
- [`src/main/resources/ValidationMessages.properties`](../../marcos/cap-09/src/main/resources/ValidationMessages.properties)
- [`src/main/resources/messages.properties`](../../marcos/cap-09/src/main/resources/messages.properties)
- [`src/test/java/com/livro/reservas/BordaDeProducaoTest.java`](../../marcos/cap-09/src/test/java/com/livro/reservas/BordaDeProducaoTest.java)
- [`src/test/java/com/livro/reservas/config/BordaWebDeTeste.java`](../../marcos/cap-09/src/test/java/com/livro/reservas/config/BordaWebDeTeste.java)
- [`src/test/java/com/livro/reservas/reserva/ReservaControllerTest.java`](../../marcos/cap-09/src/test/java/com/livro/reservas/reserva/ReservaControllerTest.java)
- [`src/test/java/com/livro/reservas/testes/ClienteDaApi.java`](../../marcos/cap-09/src/test/java/com/livro/reservas/testes/ClienteDaApi.java)
- [`src/test/java/com/livro/reservas/testes/TesteDaBordaWeb.java`](../../marcos/cap-09/src/test/java/com/livro/reservas/testes/TesteDaBordaWeb.java)

## Arquivos alterados

- [`pom.xml`](../../marcos/cap-09/pom.xml)
- [`src/main/java/com/livro/reservas/exception/ConflitoException.java`](../../marcos/cap-09/src/main/java/com/livro/reservas/exception/ConflitoException.java)
- [`src/main/java/com/livro/reservas/exception/ExcecaoDominio.java`](../../marcos/cap-09/src/main/java/com/livro/reservas/exception/ExcecaoDominio.java)
- [`src/main/java/com/livro/reservas/exception/Problema.java`](../../marcos/cap-09/src/main/java/com/livro/reservas/exception/Problema.java)
- [`src/main/java/com/livro/reservas/exception/RecursoNaoEncontradoException.java`](../../marcos/cap-09/src/main/java/com/livro/reservas/exception/RecursoNaoEncontradoException.java)
- [`src/main/java/com/livro/reservas/exception/RegraNegocioException.java`](../../marcos/cap-09/src/main/java/com/livro/reservas/exception/RegraNegocioException.java)
- [`src/main/java/com/livro/reservas/reserva/CriarReservaRequest.java`](../../marcos/cap-09/src/main/java/com/livro/reservas/reserva/CriarReservaRequest.java)
- [`src/main/java/com/livro/reservas/reserva/ReservaService.java`](../../marcos/cap-09/src/main/java/com/livro/reservas/reserva/ReservaService.java)
- [`src/main/resources/application.yml`](../../marcos/cap-09/src/main/resources/application.yml)
- [`src/test/java/com/livro/reservas/EsquemaDoBancoTest.java`](../../marcos/cap-09/src/test/java/com/livro/reservas/EsquemaDoBancoTest.java)
- [`src/test/java/com/livro/reservas/reserva/ConcorrenciaDeReservasTest.java`](../../marcos/cap-09/src/test/java/com/livro/reservas/reserva/ConcorrenciaDeReservasTest.java)
- [`src/test/java/com/livro/reservas/reserva/ConflitoDeHorarioTest.java`](../../marcos/cap-09/src/test/java/com/livro/reservas/reserva/ConflitoDeHorarioTest.java)
- [`src/test/java/com/livro/reservas/reserva/ReservaServiceTest.java`](../../marcos/cap-09/src/test/java/com/livro/reservas/reserva/ReservaServiceTest.java)
- [`src/test/java/com/livro/reservas/testes/TesteDeIntegracao.java`](../../marcos/cap-09/src/test/java/com/livro/reservas/testes/TesteDeIntegracao.java)

## Arquivos que saem

- `src/test/java/com/livro/reservas/reserva/CriacaoDeReservaTest.java`

