# Roteiro de Verificação do Capítulo 13

> Este é o texto integral do roteiro da Seção 13.7 do livro, que traz só a tabela das nove etapas. As remissões a seções ("Seção 13.5") são às seções do livro. Execute os comandos a partir da pasta [`projeto/`](../../projeto/). As requisições da etapa 5 também estão em [`requisicoes.http`](requisicoes.http), nesta pasta.

As seções anteriores mostraram cada decisão com a sua medição. Este roteiro as reúne em uma sequência única, do repositório recém-clonado ao sistema rodando atrás do *proxy*, para que qualquer pessoa do time (ou quem lê) confirme na própria máquina o que o capítulo afirmou. Cada etapa traz o resultado esperado em comentário, com os números medidos; os números de identificação dependem de quantos recursos já foram criados. As etapas de *endpoints* usam também o `jq`, uma ferramenta de linha de comando para ler JSON. O `start_interval` do *healthcheck* pede o Docker Engine 25 ou mais novo, e o `!reset` da sobreposição, o Compose 2.24 ou mais novo.

**1. Pré-requisitos e Git.** As versões, e a confirmação de que os arquivos sensíveis estão fora do controle de versão:

```bash
docker version --format '{{.Server.Version}}'    # 29.9.3 na medição
docker compose version                           # v5.7.1 na medição
git check-ignore -v .env proxy/certificados/     # as duas regras aparecem
```

**2. Segredos.** O `.env` nasce da cópia do exemplo, com dois valores aleatórios. O `openssl rand -base64` gera texto em Base64, que nunca contém `$` e, portanto, passa intacto pelos dois leitores do `.env` (Seção 13.5):

```bash
cp -n .env.exemplo .env
openssl rand -base64 24    # cole em DB_SENHA
openssl rand -base64 32    # cole em RESERVAS_JWT_SEGREDO
docker compose config --quiet && echo "configuração ok"
```

**3. Imagem.** A construção, os tamanhos, as camadas e o usuário (Seção 13.2). Para conferir o *cache*, mude um comentário em qualquer classe e reconstrua: só a compilação e a última camada saem sem `CACHED`.

```bash
docker compose build api                # fria: ~1 min 20 s
docker image ls reservas:1.0            # 413MB em disco, 133MB conteúdo
docker history reservas:1.0             # 62.3MB dependências, 135kB app
docker run --rm --entrypoint id reservas:1.0   # uid=10001(reservas)
docker compose --progress plain build api 2>&1 \
  | grep -E 'CACHED|DONE'               # depois de mudar uma classe
```

**4. Subida do zero.** A primeira subida de um volume novo, com a guarda da V4 e as variáveis do administrador pelo *shell* (Seção 13.5):

```bash
docker compose down -v
docker compose up -d                 # a api sai com código 1
docker compose logs api | grep -m1 -A2 'SQL State'   # P0001 e a V4
read -rs ADMIN_SENHA_HASH            # cole o hash $2y$10$... e Enter
export ADMIN_EMAIL=admin@empresa.example ADMIN_SENHA_HASH
docker compose up -d
docker compose logs -f api           # "Successfully applied 2 migrations"
                                     # e "Started ReservasApplication"
unset ADMIN_EMAIL ADMIN_SENHA_HASH
docker compose up -d                 # recria a api sem as variáveis
docker inspect reservas-api-1 \
  --format '{{range .Config.Env}}{{println .}}{{end}}' | grep ADMIN
                                     # ADMIN_EMAIL= e ADMIN_SENHA_HASH=
```

**5. *Endpoints*.** O arquivo `.http` abaixo segue a sintaxe aceita pelos clientes HTTP dos editores mais comuns (a extensão REST Client do VS Code e o cliente HTTP das IDEs da JetBrains). Uma única variável, `@base`, troca a topologia: a primeira linha aponta para a API publicada, e a linha comentada, para o *proxy* da Seção 13.6, cujo certificado autoassinado o editor precisa ser configurado para aceitar. A reserva usa uma data futura, de segunda a sexta, entre 8h e 20h (RN03 a RN05).

```http
@base = http://localhost:8080/api/v1
# @base = https://localhost:8443/api/v1
@tokenAdmin = cole-aqui-o-token-do-login-do-admin
@tokenMarina = cole-aqui-o-token-do-login-da-marina

### Login do administrador (copie o token para @tokenAdmin)
POST {{base}}/auth/login
Content-Type: application/json

{"email": "admin@empresa.example", "senha": "<senha do admin>"}

### Sala nova: 201 e Location absoluto
POST {{base}}/salas
Authorization: Bearer {{tokenAdmin}}
Content-Type: application/json

{"nome": "Cedro", "capacidade": 10, "localizacao": "2º andar"}

### Conta da Marina: 201, sem Location
POST {{base}}/auth/registrar
Content-Type: application/json

{"nome": "Marina", "email": "marina@empresa.example",
 "senha": "marina-senha-forte-1"}

### Login da Marina (copie o token para @tokenMarina)
POST {{base}}/auth/login
Content-Type: application/json

{"email": "marina@empresa.example", "senha": "marina-senha-forte-1"}

### Reserva: 201 e Location absoluto
POST {{base}}/reservas
Authorization: Bearer {{tokenMarina}}
Content-Type: application/json

{"salaId": 1, "titulo": "Planejamento",
 "inicio": "2026-12-07T10:00:00-03:00",
 "fim": "2026-12-07T11:00:00-03:00", "numeroParticipantes": 6}
```

As respostas medidas no banco recém-criado, encurtadas:

```text
HTTP/1.1 201
Location: http://localhost:8080/api/v1/salas/1
{"id":1,"nome":"Cedro","capacidade":10,"localizacao":"2º andar",
 "recursos":null,"ativa":true}

HTTP/1.1 201
{"id":2,"nome":"Marina","email":"marina@empresa.example",
 "papel":"ROLE_USER"}

HTTP/1.1 201
Location: http://localhost:8080/api/v1/reservas/1
{"id":1,"salaId":1,"salaNome":"Cedro","usuarioId":2,
 "titulo":"Planejamento","inicio":"2026-12-07T10:00:00-03:00",
 "fim":"2026-12-07T11:00:00-03:00","numeroParticipantes":6,
 "status":"CONFIRMADA","motivoCancelamento":null,"canceladoEm":null}
```

Marina recebeu o `id` 2 porque o administrador da V4 é o usuário 1. Os dois `Location` são absolutos e apontam para o endereço que o cliente usou, como a Seção 7.2 exige.

**6. Persistência.** O ciclo de vida dos dados separado do ciclo de vida dos contêineres (Seção 13.4):

```bash
docker compose down                       # contêineres e redes saem
docker volume ls --filter name=reservas   # reservas_dados-banco fica
docker compose up -d
docker compose logs api | grep 'up to date'   # nenhuma migration nova
docker compose exec banco psql -U reservas -d reservas \
  -c 'select version, success from flyway_schema_history'   # 1 a 5, t
```

A consulta ao histórico do Flyway, medida depois do `down` e da nova subida:

```text
 version |               description                | success
---------+------------------------------------------+---------
 1       | criar tabela usuarios                    | t
 2       | criar tabela salas                       | t
 3       | criar tabela reservas                    | t
 4       | inserir admin inicial                    | t
 5       | adicionar exclusao sobreposicao reservas | t
(5 rows)
```

**7. Rede, parada e memória.** O banco isolado, a parada graciosa e o *heap* da JVM (Seções 13.2 e 13.4):

```bash
nc -z localhost 5432 || echo "5432 fechada"
docker compose exec banco ip route        # sem rota "default"
docker compose stop api                   # menos de 1 s
docker compose logs api | tail -5         # "Graceful shutdown complete"
docker inspect reservas-api-1 --format '{{.State.ExitCode}}'      # 143
docker run --rm -m 512m --entrypoint java reservas:1.0 \
  -XX:+PrintFlagsFinal -version | grep ' MaxHeapSize'   # 402653184
```

A parada medida nesta etapa levou 0,42 s, e as últimas linhas do *log* mostram a ordem do desligamento gracioso (encurtadas):

```text
GracefulShutdown : Commencing graceful shutdown. Waiting for active
                   requests to complete
GracefulShutdown : Graceful shutdown complete
LocalContainerEntityManagerFactoryBean : Closing JPA EntityManagerFactory
HikariDataSource : HikariPool-1 - Shutdown initiated...
HikariDataSource : HikariPool-1 - Shutdown completed.
```

**8. Segredos fora da imagem.** A varredura com controle positivo da Seção 13.5. A primeira contagem precisa ser maior que zero; se não for, a busca está errada, e os zeros seguintes não significam nada:

```bash
mkdir -p /tmp/imagem && docker save reservas:1.0 -o /tmp/imagem/i.tar
tar -xf /tmp/imagem/i.tar -C /tmp/imagem
conteudo() { for f in $(find /tmp/imagem/blobs -type f); do
  gzip -dc "$f" 2>/dev/null || cat "$f"; done; }
conteudo | grep -a -c 'reservas:x:10001'     # controle: 3
conteudo | grep -a -c "$(grep ^DB_SENHA= .env | cut -d= -f2-)"   # 0
conteudo | grep -a -c \
  "$(grep ^RESERVAS_JWT_SEGREDO= .env | cut -d= -f2-)"           # 0
```

**9. *Proxy* reverso.** A topologia da Seção 13.6, com o certificado gerado na hora. O `ADM` guarda o *token* do administrador, obtido pelo `/auth/login` do *proxy*:

```bash
mkdir -p proxy/certificados
openssl req -x509 -newkey rsa:2048 -nodes -days 30 -subj /CN=localhost \
  -addext subjectAltName=DNS:localhost \
  -keyout proxy/certificados/localhost.key \
  -out proxy/certificados/localhost.crt
docker compose down
docker compose -f compose.yaml -f compose.proxy.yaml up -d
P=https://localhost:8443/api/v1
JSON='Content-Type: application/json'
ADM=$(curl -sk -X POST $P/auth/login -H "$JSON" \
  -d '{"email":"admin@empresa.example","senha":"<senha do admin>"}' \
  | jq -r .token)
curl -ski -X POST $P/salas -H "Authorization: Bearer $ADM" -H "$JSON" \
  -d '{"nome":"Ipê","capacidade":8,"localizacao":"térreo"}' \
  | grep -i '^Location'          # https://localhost:8443/api/v1/salas/N
curl -sk https://localhost:8443/v3/api-docs | jq -c .servers
                                 # [{"url":"https://localhost:8443",...}]
curl -ski -X POST $P/salas -H "Authorization: Bearer $ADM" -H "$JSON" \
  -H 'X-Forwarded-Host: atacante.example' -H 'X-Forwarded-Port: 1' \
  -d '{"nome":"Jatobá","capacidade":8,"localizacao":"térreo"}' \
  | grep -i '^Location'          # continua https://localhost:8443/...
nc -z localhost 8080 || echo "8080 fechada: só o proxy está exposto"
```

Para ver o problema antes da solução, basta trocar, na sobreposição, o valor da variável para `none`, e acrescentar `proxy_redirect off;` ao bloco `location` do `nginx.conf`: o `Location` volta a ser `http://api:8080/...`.

Se todas as etapas produziram os resultados dos comentários, o que o capítulo afirmou vale também na máquina de quem leu.
