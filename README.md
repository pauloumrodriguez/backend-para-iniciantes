# Engenharia de Backend na Prática: Do Requisito à Produção

Material complementar do livro: o código completo do Sistema de Reserva de Salas, os exemplos de cada capítulo e os apêndices publicados online.

## Como este repositório está organizado

| Pasta | Conteúdo |
| :--- | :--- |
| [`projeto/`](projeto/) | O sistema completo, no estado final do livro (Capítulo 14): código, testes, migrations, Dockerfile e Compose. |
| [`capitulos/`](capitulos/) | Uma pasta por capítulo, com os exemplos HTTP e SQL, os arquivos do projeto que o capítulo apresenta e o gabarito das perguntas. |
| [`apendice-a/`](apendice-a/) | Apêndice A — Java & Spring de Sobrevivência. |
| [`apendice-b/`](apendice-b/) | Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução. |
| [`glossario/`](glossario/) | Glossário com os termos técnicos do livro. |

## Capítulos


**Parte I — Fundamentos e Visão Panorâmica**

- [Capítulo 1 — Como a Web e o HTTP Funcionam na Prática](capitulos/capitulo-01-http/)
- [Capítulo 2 — Entendendo o Problema: Requisitos, Atores e Regras de Negócio do Sistema de Reserva de Salas](capitulos/capitulo-02-requisitos/)

**Parte II — Arquitetura, Modelagem e Trade-offs**

- [Capítulo 3 — System Design: Monólito Modular vs. Microsserviços vs. Serverless](capitulos/capitulo-03-system-design/)
- [Capítulo 4 — Arquitetura de Aplicação: Camadas vs. Hexagonal vs. Clean](capitulos/capitulo-04-arquitetura-de-aplicacao/)
- [Capítulo 5 — Low-Level Design: Repository + DTO + Strategy vs. Transaction Script vs. DDD Tático](capitulos/capitulo-05-low-level-design/)
- [Capítulo 6 — Modelagem Relacional e Persistência: PostgreSQL + JPA/Flyway vs. Documentos vs. Em Memória/Arquivo](capitulos/capitulo-06-persistencia/)
- [Capítulo 7 — Contratos de API: REST + JSON + OpenAPI vs. GraphQL vs. gRPC](capitulos/capitulo-07-contratos-de-api/)

**Parte III — Construindo o Núcleo do Sistema**

- [Capítulo 8 — Estrutura do Projeto, Configuração e Migrations com Flyway](capitulos/capitulo-08-estrutura-e-flyway/)
- [Capítulo 9 — Autenticação e Controle de Acesso (Spring Security, BCrypt e JWT)](capitulos/capitulo-09-autenticacao/)
- [Capítulo 10 — Catálogo de Salas, Disponibilidade, Agenda e Regras de Período](capitulos/capitulo-10-catalogo-de-salas/)
- [Capítulo 11 — O Motor de Reservas: Concorrência, Travas Pessimistas e Defesa em Profundidade](capitulos/capitulo-11-motor-de-reservas/)

**Parte IV — Qualidade e Produção**

- [Capítulo 12 — Pirâmide de Testes: JUnit 5, Mockito, `@WebMvcTest` e Testcontainers](capitulos/capitulo-12-testes/)
- [Capítulo 13 — Empacotando e Orquestrando com Docker e Docker Compose](capitulos/capitulo-13-docker/)
- [Capítulo 14 — Preparando para o Mundo Real](capitulos/capitulo-14-producao/)

## Como rodar o projeto

Requisitos: Java 21, Maven 3.9 ou superior e Docker (com Docker Compose).

```bash
cd projeto
cp .env.exemplo .env      # preencha DB_SENHA e RESERVAS_JWT_SEGREDO
docker compose up --build # sobe a API e o PostgreSQL
```

Na primeira partida de um banco novo, o administrador inicial é criado a partir de `ADMIN_EMAIL` e `ADMIN_SENHA_HASH`, passados pelo shell, como explica o Capítulo 13.

A documentação da API fica no Swagger UI, em `http://localhost:8080/swagger-ui.html`. Os testes automatizados usam Testcontainers e precisam do Docker em execução:

```bash
cd projeto
mvn test
```

Os detalhes de cada passo estão nos Capítulos 8 (estrutura e configuração), 12 (testes), 13 (Docker e Compose) e 14 (produção).
