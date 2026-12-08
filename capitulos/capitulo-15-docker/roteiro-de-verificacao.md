# Roteiro de Verificação do Capítulo 15

As seções do capítulo mostraram cada decisão com a sua medição. Este roteiro as reúne em nove etapas, do projeto recém-copiado ao sistema atrás do *proxy*, para que qualquer pessoa confirme na própria máquina o que o capítulo afirmou. Cada etapa traz, em comentário, o resultado esperado e o número medido. Os seus números vão ser outros: importam as proporções e os desfechos.

**Antes de começar.** O roteiro parte do projeto no estado do Capítulo 15, que é o marco do Capítulo 14 mais os arquivos de [`estado-do-capitulo/`](estado-do-capitulo/). A partir da raiz do repositório:

```bash
cp -r marcos/cap-14 ../reservas-cap15
cp -r capitulos/capitulo-15-docker/estado-do-capitulo/. ../reservas-cap15/
rm ../reservas-cap15/README.md
cd ../reservas-cap15
```

Os comandos seguintes rodam dentro de `reservas-cap15`. A etapa 9 usa também o `jq`, uma ferramenta de linha de comando para ler JSON. O `start_interval` do *healthcheck* pede o Docker Engine 25 ou mais novo, e o `!reset` da sobreposição, o Compose 2.24 ou mais novo.

**1. Pré-requisitos.** As versões, e a confirmação de que o `.env` e os certificados ficam fora do Git (Seção 15.6):

```bash
docker version --format '{{.Server.Version}}'    # 29.9.3 na medição
docker compose version                           # 5.7.1 na medição
git init -q && git check-ignore -v .env proxy/certificados/
                                                 # as duas regras aparecem
```

**2. Segredos.** O `.env` nasce da cópia do exemplo, com dois valores aleatórios. O `openssl rand -base64` gera texto em Base64, que nunca contém `$` e passa intacto pelos dois leitores do `.env` (Seção 15.6):

```bash
cp -n .env.exemplo .env
openssl rand -base64 24    # cole em DB_SENHA
openssl rand -base64 32    # cole em RESERVAS_JWT_SEGREDO
docker compose config --quiet && echo "configuração ok"
```

**3. Imagem.** A construção, os tamanhos, as camadas e o usuário (Seção 15.3). Para conferir o *cache*, mude um comentário em qualquer classe e reconstrua: só a compilação e a última camada saem sem `CACHED`.

```bash
docker compose build api                # a frio: 1 min 32 s
docker image ls reservas:1.0            # 418 MB em disco, 135 MB de conteúdo
docker history reservas:1.0 | head -8   # 65MB de dependências, 139kB da aplicação
docker run --rm --entrypoint id reservas:1.0   # uid=10001(reservas)
docker compose --progress plain build api 2>&1 \
  | grep -E 'CACHED|DONE'               # depois de mudar uma classe: 8 s
```

**4. Subida do zero.** A primeira subida de um volume vazio, com a guarda da V5 e as variáveis do administrador passadas pelo terminal (Seção 15.6). O *hash* é o BCrypt da senha escolhida; o Capítulo 10 mostra como gerá-lo.

```bash
docker compose down -v
docker compose up -d                 # a api sai com código 1
docker compose logs api | grep -m1 -A2 'SQL State'
                                     # P0001 e "V5: defina ADMIN_EMAIL..."
read -rs ADMIN_SENHA_HASH            # cole o hash $2y$10$... e Enter
export ADMIN_EMAIL=admin@empresa.example ADMIN_SENHA_HASH
docker compose up -d
docker compose logs api | grep -E 'applied|Started Res'
                                     # "Successfully applied 1 migration
                                     #  ... now at version v5" e "Started"
unset ADMIN_EMAIL ADMIN_SENHA_HASH
docker compose up -d                 # recria a api sem as variáveis
docker inspect reservas-api-1 \
  --format '{{range .Config.Env}}{{println .}}{{end}}' | grep ADMIN
                                     # ADMIN_EMAIL= e ADMIN_SENHA_HASH=
```

O segundo `up` aplica só a V5, porque as quatro primeiras ficaram da tentativa anterior. Medido a partir do volume vazio: o banco ficou saudável 2 segundos depois do `up`, e a API registrou o `Started` aos 8,4 segundos.

**5. As rotas.** Carregue o elenco do livro e execute o [`requisicoes.http`](requisicoes.http) desta pasta, com a variável `@base` na primeira linha:

```bash
docker compose exec -T banco psql -U reservas -d reservas \
  < CAMINHO-DO-REPOSITORIO/capitulos/elenco.sql
```

Os dois `201` trazem um `Location` absoluto, `http://localhost:8080/api/v1/...`, e o documento OpenAPI anuncia o mesmo endereço em `servers`.

**6. Persistência.** O ciclo de vida dos dados separado do ciclo de vida dos contêineres (Seção 15.5):

```bash
docker compose down                       # contêineres e redes saem
docker volume ls --filter name=reservas   # reservas_dados-banco fica
docker compose up -d
docker compose logs api | grep 'up to date'   # nenhuma migration nova
docker compose exec banco psql -U reservas -d reservas \
  -c 'select version, description, success from flyway_schema_history'
```

```text
 version |               description                | success
---------+------------------------------------------+---------
 1       | criar tabela usuarios                    | t
 2       | criar tabela salas                       | t
 3       | criar tabela reservas                    | t
 4       | adicionar exclusao sobreposicao reservas | t
 5       | inserir admin inicial                    | t
```

**7. Rede, parada e memória.** O banco isolado, a parada graciosa e o *heap* da JVM (Seções 15.3 e 15.5):

```bash
nc -z localhost 5432 || echo "5432 fechada"
docker compose exec banco ip route        # sem rota "default"
time docker compose stop api              # 0,37 s na medição
docker compose logs api | tail -5         # "Graceful shutdown complete"
docker inspect reservas-api-1 --format '{{.State.ExitCode}}'      # 143
docker run --rm -m 512m --entrypoint java reservas:1.0 \
  -XX:+PrintFlagsFinal -version | grep ' MaxHeapSize'
                                          # 402653184, ou seja, 384 MiB
docker compose start api
```

**8. Nenhum segredo na imagem.** A varredura com controle positivo da Seção 15.6. A primeira contagem precisa ser maior que zero; se não for, a busca está errada, e os zeros seguintes não significam nada:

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

**9. *Proxy* reverso.** A topologia da Seção 15.7, com o certificado gerado na hora. O `ADM` guarda o *token* do administrador do elenco, obtido pelo `/auth/login` do próprio *proxy*:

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
  -d '{"email":"admin@empresa.example","senha":"senha-de-teste-123"}' \
  | jq -r .token)
curl -ski -X POST $P/salas -H "Authorization: Bearer $ADM" -H "$JSON" \
  -d '{"nome":"Sala Jatobá","capacidade":8,"localizacao":"Térreo"}' \
  | grep -i '^Location'          # https://localhost:8443/api/v1/salas/N
curl -sk https://localhost:8443/v3/api-docs | jq -c .servers
                                 # [{"url":"https://localhost:8443",...}]
curl -ski -X POST $P/salas -H "Authorization: Bearer $ADM" -H "$JSON" \
  -H 'X-Forwarded-Host: atacante.example' -H 'X-Forwarded-Port: 1' \
  -H 'X-Forwarded-Proto: http' \
  -d '{"nome":"Sala Mogno","capacidade":8,"localizacao":"Térreo"}' \
  | grep -i '^Location'          # continua https://localhost:8443/...
nc -z localhost 8080 || echo "8080 fechada: só o proxy está exposto"
```

Para ver o problema antes da solução, troque, na sobreposição, o valor de `SERVER_FORWARD_HEADERS_STRATEGY` para `none` e suba de novo: o `Location` passa a ser `https://localhost/api/v1/...`, sem a porta, e o documento OpenAPI anuncia `http://api:8080`. É a primeira linha da tabela da Seção 15.7.

Se todas as etapas produziram os resultados dos comentários, o que o capítulo afirmou vale também na sua máquina. Para desfazer tudo: `docker compose -f compose.yaml -f compose.proxy.yaml down -v`.
