# Capítulo 12 — Pirâmide de Testes: JUnit 5, Mockito, `@WebMvcTest` e Testcontainers

Parte IV — Qualidade e Produção

## Nesta pasta

- [`gabarito.md`](gabarito.md): respostas comentadas das perguntas do fim do capítulo e Próximos Passos de Evolução.

## Código do projeto citado neste capítulo

Os arquivos abaixo estão no projeto completo, em [`projeto/`](../../projeto/), na versão final do livro (Capítulo 14). Os capítulos seguintes podem ter acrescentado trechos a alguns deles.

**Apresentados neste capítulo**

- [`src/test/java/com/livro/reservas/BordaDeProducaoTest.java`](../../projeto/src/test/java/com/livro/reservas/BordaDeProducaoTest.java)
- [`src/test/java/com/livro/reservas/ContratoOpenApiTest.java`](../../projeto/src/test/java/com/livro/reservas/ContratoOpenApiTest.java)
- [`src/test/java/com/livro/reservas/EsquemaDoBancoTest.java`](../../projeto/src/test/java/com/livro/reservas/EsquemaDoBancoTest.java)
- [`src/test/java/com/livro/reservas/config/BordaWebDeTeste.java`](../../projeto/src/test/java/com/livro/reservas/config/BordaWebDeTeste.java)
- [`src/test/java/com/livro/reservas/reserva/AtualizacaoPerdidaTest.java`](../../projeto/src/test/java/com/livro/reservas/reserva/AtualizacaoPerdidaTest.java)
- [`src/test/java/com/livro/reservas/reserva/ConcorrenciaDeReservasTest.java`](../../projeto/src/test/java/com/livro/reservas/reserva/ConcorrenciaDeReservasTest.java)
- [`src/test/java/com/livro/reservas/reserva/ConflitoDeHorarioTest.java`](../../projeto/src/test/java/com/livro/reservas/reserva/ConflitoDeHorarioTest.java)
- [`src/test/java/com/livro/reservas/reserva/ConsultasPorRotaTest.java`](../../projeto/src/test/java/com/livro/reservas/reserva/ConsultasPorRotaTest.java)
- [`src/test/java/com/livro/reservas/reserva/ReservaControllerTest.java`](../../projeto/src/test/java/com/livro/reservas/reserva/ReservaControllerTest.java)
- [`src/test/java/com/livro/reservas/reserva/ReservaServiceTest.java`](../../projeto/src/test/java/com/livro/reservas/reserva/ReservaServiceTest.java)
- [`src/test/java/com/livro/reservas/reserva/validacao/RegrasDeReservaTest.java`](../../projeto/src/test/java/com/livro/reservas/reserva/validacao/RegrasDeReservaTest.java)
- [`src/test/java/com/livro/reservas/reserva/validacao/ValidacaoConflitoHorarioStrategyTest.java`](../../projeto/src/test/java/com/livro/reservas/reserva/validacao/ValidacaoConflitoHorarioStrategyTest.java)
- [`src/test/java/com/livro/reservas/sala/validacao/ValidacaoDataFuturaStrategyTest.java`](../../projeto/src/test/java/com/livro/reservas/sala/validacao/ValidacaoDataFuturaStrategyTest.java)
- [`src/test/java/com/livro/reservas/sala/validacao/ValidacaoDuracaoReservaStrategyTest.java`](../../projeto/src/test/java/com/livro/reservas/sala/validacao/ValidacaoDuracaoReservaStrategyTest.java)
- [`src/test/java/com/livro/reservas/sala/validacao/ValidacaoHorarioFuncionamentoStrategyTest.java`](../../projeto/src/test/java/com/livro/reservas/sala/validacao/ValidacaoHorarioFuncionamentoStrategyTest.java)
- [`src/test/java/com/livro/reservas/security/JwtAuthenticationFilterTest.java`](../../projeto/src/test/java/com/livro/reservas/security/JwtAuthenticationFilterTest.java)
- [`src/test/java/com/livro/reservas/testes/CenarioDeTeste.java`](../../projeto/src/test/java/com/livro/reservas/testes/CenarioDeTeste.java)
- [`src/test/java/com/livro/reservas/testes/Corrida.java`](../../projeto/src/test/java/com/livro/reservas/testes/Corrida.java)
- [`src/test/java/com/livro/reservas/testes/PostgresDeTeste.java`](../../projeto/src/test/java/com/livro/reservas/testes/PostgresDeTeste.java)
- [`src/test/java/com/livro/reservas/testes/RelogioDeTeste.java`](../../projeto/src/test/java/com/livro/reservas/testes/RelogioDeTeste.java)
- [`src/test/java/com/livro/reservas/testes/SessaoParalela.java`](../../projeto/src/test/java/com/livro/reservas/testes/SessaoParalela.java)
- [`src/test/java/com/livro/reservas/testes/TesteDaBordaWeb.java`](../../projeto/src/test/java/com/livro/reservas/testes/TesteDaBordaWeb.java)
- [`src/test/java/com/livro/reservas/testes/TesteDeIntegracao.java`](../../projeto/src/test/java/com/livro/reservas/testes/TesteDeIntegracao.java)
- [`src/test/java/com/livro/reservas/usuario/AuthControllerTest.java`](../../projeto/src/test/java/com/livro/reservas/usuario/AuthControllerTest.java)
- [`src/test/java/com/livro/reservas/usuario/CorridaDeAdministradoresTest.java`](../../projeto/src/test/java/com/livro/reservas/usuario/CorridaDeAdministradoresTest.java)

**Configuração, migrations e infraestrutura**

- [`pom.xml`](../../projeto/pom.xml)
- [`src/main/resources/application.yml`](../../projeto/src/main/resources/application.yml)
- [`src/test/resources/application-teste.yml`](../../projeto/src/test/resources/application-teste.yml)
- [`src/test/resources/contrato/openapi.json`](../../projeto/src/test/resources/contrato/openapi.json)

