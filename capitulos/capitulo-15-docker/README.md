# Capítulo 15 — Empacotamento e Execução com Docker e Docker Compose

Parte V — Sob Demanda

## Nesta pasta

- [`estado-do-capitulo/`](estado-do-capitulo/): os arquivos do Compose e do nginx na forma simples em que o capítulo os imprime.
- [`requisicoes.http`](requisicoes.http): as requisições do capítulo, prontas para executar, na ordem do livro.
- [`roteiro-de-verificacao.md`](roteiro-de-verificacao.md): o roteiro de verificação do capítulo, com os comandos de cada etapa e o resultado esperado.
- [`gabarito.md`](gabarito.md): respostas comentadas das perguntas do fim do capítulo e Próximos Passos de Evolução.

## O projeto ao fim do capítulo

O estado do projeto ao fim deste capítulo é o projeto completo, em [`projeto/`](../../projeto/). O Capítulo 16 ainda divide o `compose.yaml` em três arquivos e revisa o `nginx.conf`; a forma que este capítulo imprime está em [`estado-do-capitulo/`](estado-do-capitulo/).

## Arquivos novos

- [`.dockerignore`](../../projeto/.dockerignore)
- [`Dockerfile`](../../projeto/Dockerfile)
- [`compose.proxy.yaml`](../../projeto/compose.proxy.yaml)
- [`compose.yaml`](../../projeto/compose.yaml)
- [`proxy/nginx.conf`](../../projeto/proxy/nginx.conf)

## Arquivos alterados

- [`.env.exemplo`](../../projeto/.env.exemplo)
- [`.gitignore`](../../projeto/.gitignore)
- [`pom.xml`](../../projeto/pom.xml)
- [`src/main/resources/application.yml`](../../projeto/src/main/resources/application.yml)

