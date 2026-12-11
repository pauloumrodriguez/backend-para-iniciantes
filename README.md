# Backend para Iniciantes: Um Guia dos Requisitos à Produção

Material complementar do livro: o código do Sistema de Reserva de Salas, completo e capítulo a capítulo, os arquivos de exemplo de cada capítulo e os apêndices, que são publicados só aqui.

## Como este repositório está organizado

| Pasta | Conteúdo |
| :--- | :--- |
| [`projeto/`](projeto/) | O sistema completo, no estado final do livro (Capítulos 15 e 16): código, 134 testes, *migrations* V1 a V5, `Dockerfile` e arquivos do Compose. |
| [`marcos/`](marcos/) | O projeto no estado em que cada capítulo de construção o deixa, do Capítulo 4 ao 14, com os testes passando. |
| [`capitulos/`](capitulos/) | Uma pasta por capítulo, com as requisições `.http`, os comandos SQL, os roteiros de verificação, a lista dos arquivos que o capítulo apresenta e o gabarito das perguntas. |
| [`apendice-a/`](apendice-a/) | Apêndice A — Java & Spring de Sobrevivência. |
| [`apendice-b/`](apendice-b/) | Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução. |
| [`glossario/`](glossario/) | Os termos técnicos do livro, em ordem alfabética. |

## Capítulos

**Parte I — O Problema e a Decisão do Dia Zero**

- [Capítulo 1 — Como a Web e o HTTP Funcionam na Prática](capitulos/capitulo-01-http/)
- [Capítulo 2 — Entendendo o Problema: Requisitos, Atores e Regras de Negócio do Sistema de Reserva de Salas](capitulos/capitulo-02-requisitos/)
- [Capítulo 3 — A Decisão do Dia Zero](capitulos/capitulo-03-decisao-do-dia-zero/)

**Parte II — O Coração do Negócio**

- [Capítulo 4 — A Primeira Regra](capitulos/capitulo-04-a-primeira-regra/)
- [Capítulo 5 — Quando as Regras se Multiplicam](capitulos/capitulo-05-regras-que-se-multiplicam/)

**Parte III — A Primeira Fatia Ganha Corpo**

- [Capítulo 6 — O Esqueleto Andante](capitulos/capitulo-06-esqueleto-andante/)
- [Capítulo 7 — A Memória Durável](capitulos/capitulo-07-memoria-duravel/)
- [Capítulo 8 — Duas Pessoas, Uma Sala](capitulos/capitulo-08-concorrencia/)
- [Capítulo 9 — A Fatia Chega à Rede](capitulos/capitulo-09-a-fatia-chega-a-rede/)
- [Capítulo 10 — Quem Está Pedindo](capitulos/capitulo-10-autenticacao/)

**Parte IV — Novas Fatias, o Mesmo Laço**

- [Capítulo 11 — O Catálogo de Salas](capitulos/capitulo-11-catalogo-de-salas/)
- [Capítulo 12 — Disponibilidade e Agenda](capitulos/capitulo-12-disponibilidade-e-agenda/)
- [Capítulo 13 — O Ciclo de Vida da Reserva e a Gestão de Contas](capitulos/capitulo-13-ciclo-de-vida-e-contas/)
- [Capítulo 14 — O Contrato Publicado e a Suíte de Testes](capitulos/capitulo-14-contrato-e-testes/)

**Parte V — Sob Demanda**

- [Capítulo 15 — Empacotamento e Execução com Docker e Docker Compose](capitulos/capitulo-15-docker/)
- [Capítulo 16 — Preparando para o Mundo Real](capitulos/capitulo-16-producao/)

## Como acompanhar o livro

Há dois jeitos. O primeiro é escrever o código junto com o texto, a partir do Capítulo 4, e comparar o seu projeto com o marco do capítulo quando terminar. O segundo é partir do marco de qualquer capítulo e seguir dali. Cada marco é um projeto Maven completo:

```bash
cd marcos/cap-08
mvn test
```

Os marcos 4, 5 e 6 rodam só com Java 21 e Maven 3.9 ou superior. Do 7 em diante, os testes sobem um PostgreSQL 16 em um contêiner, com o Testcontainers, e precisam do Docker em execução.

## Como rodar o projeto completo

Requisitos: Java 21, Maven 3.9 ou superior e Docker, com o Docker Compose.

```bash
cd projeto
cp .env.exemplo .env          # preencha DB_SENHA e RESERVAS_JWT_SEGREDO
                              # (openssl rand -base64 32 gera um valor)
read -rs ADMIN_SENHA_HASH     # cole o hash BCrypt da senha do administrador
export ADMIN_EMAIL=admin@empresa.example ADMIN_SENHA_HASH
docker compose up -d --build  # sobe a API e o PostgreSQL
unset ADMIN_EMAIL ADMIN_SENHA_HASH
```

As duas variáveis do administrador só são lidas na primeira partida de um banco novo, pela *migration* V5. O Capítulo 10 mostra como gerar o *hash* sem deixar a senha no histórico do terminal, e o Capítulo 15 explica por que ele é passado pelo terminal, e não pelo `.env`. A API responde em `http://localhost:8080/api/v1`, e o contrato fica no Swagger UI, em `http://localhost:8080/swagger-ui.html`.

Para os testes:

```bash
cd projeto
mvn test
```

A configuração de produção, com segredos em arquivo e o *proxy* reverso na frente, está no Capítulo 16 e no roteiro de verificação da pasta dele.

## Integração contínua

O arquivo que o Capítulo 6 apresenta está em `projeto/.github/workflows/ci.yml`, no lugar em que ficaria em um projeto próprio. O GitHub só executa os arquivos da pasta `.github` da raiz, e por isso este repositório tem o seu próprio, que roda os mesmos testes dentro de `projeto/`.

## Licença

O código deste repositório, isto é, as pastas `projeto/` e `marcos/` e os arquivos `.http`, `.sql` e de configuração de `capitulos/`, está sob a licença MIT, descrita no arquivo [`LICENSE`](LICENSE).

Os textos, isto é, `apendice-a/`, `apendice-b/`, `glossario/`, os gabaritos e os `README` das pastas, são parte do livro *Backend para Iniciantes: Um Guia dos Requisitos à Produção*. Copyright © 2026 Paulo Ubiratan. Todos os direitos reservados. Você pode lê-los aqui à vontade, mas não pode reproduzi-los nem distribuí-los sem autorização do autor.
