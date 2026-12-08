# Capítulo 16 — Preparando para o Mundo Real

Parte V — Sob Demanda

## Nesta pasta

- [`roteiro-de-verificacao.md`](roteiro-de-verificacao.md): o roteiro de verificação do capítulo, com os comandos de cada etapa e o resultado esperado.
- [`gabarito.md`](gabarito.md): respostas comentadas das perguntas do fim do capítulo e Próximos Passos de Evolução.

## O projeto ao fim do capítulo

O estado do projeto ao fim deste capítulo é o projeto completo, em [`projeto/`](../../projeto/).

As listas abaixo comparam o projeto final com o marco do Capítulo 14 e incluem, portanto, os arquivos do Capítulo 15.

## Arquivos novos

- [`.dockerignore`](../../projeto/.dockerignore)
- [`Dockerfile`](../../projeto/Dockerfile)
- [`compose.override.yaml`](../../projeto/compose.override.yaml)
- [`compose.prod.yaml`](../../projeto/compose.prod.yaml)
- [`compose.proxy.yaml`](../../projeto/compose.proxy.yaml)
- [`compose.yaml`](../../projeto/compose.yaml)
- [`proxy/nginx.conf`](../../projeto/proxy/nginx.conf)
- [`src/main/java/com/livro/reservas/comum/IdDaRequisicaoFilter.java`](../../projeto/src/main/java/com/livro/reservas/comum/IdDaRequisicaoFilter.java)
- [`src/main/java/com/livro/reservas/config/ObservabilidadeConfig.java`](../../projeto/src/main/java/com/livro/reservas/config/ObservabilidadeConfig.java)

## Arquivos alterados

- [`.env.exemplo`](../../projeto/.env.exemplo)
- [`.gitignore`](../../projeto/.gitignore)
- [`pom.xml`](../../projeto/pom.xml)
- [`src/main/java/com/livro/reservas/config/OpenApiConfig.java`](../../projeto/src/main/java/com/livro/reservas/config/OpenApiConfig.java)
- [`src/main/java/com/livro/reservas/config/SecurityConfig.java`](../../projeto/src/main/java/com/livro/reservas/config/SecurityConfig.java)
- [`src/main/java/com/livro/reservas/exception/ErroForaDoMvcController.java`](../../projeto/src/main/java/com/livro/reservas/exception/ErroForaDoMvcController.java)
- [`src/main/java/com/livro/reservas/exception/GlobalExceptionHandler.java`](../../projeto/src/main/java/com/livro/reservas/exception/GlobalExceptionHandler.java)
- [`src/main/java/com/livro/reservas/exception/Problemas.java`](../../projeto/src/main/java/com/livro/reservas/exception/Problemas.java)
- [`src/main/resources/application.yml`](../../projeto/src/main/resources/application.yml)
- [`src/test/java/com/livro/reservas/config/BordaWebDeTeste.java`](../../projeto/src/test/java/com/livro/reservas/config/BordaWebDeTeste.java)
- [`src/test/resources/contrato/openapi.json`](../../projeto/src/test/resources/contrato/openapi.json)

