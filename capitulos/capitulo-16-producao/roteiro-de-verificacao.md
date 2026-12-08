# Roteiro de Verificação do Capítulo 16

As seções do capítulo mostraram cada decisão com a sua medição. Este roteiro as reúne em doze etapas, da suíte de testes ao *backup* restaurado, para que qualquer pessoa do time confirme no próprio servidor o que o capítulo afirmou. Cada etapa traz, em comentário, o resultado esperado e o número medido. Os seus números vão ser outros: importam as proporções e os desfechos.

**Antes de começar.** O ensaio usa uma cópia da pasta [`projeto/`](../../projeto/) no papel do servidor. Em um servidor de verdade bastariam os arquivos do Compose, a pasta `proxy/` e os segredos, porque a imagem chega pronta. A partir da raiz do repositório, a cópia e o certificado do ensaio (o mesmo da Seção 15.7):

```bash
cp -r projeto ../reservas-producao
cd ../reservas-producao
mkdir -p proxy/certificados
openssl req -x509 -newkey rsa:2048 -nodes -days 30 -subj /CN=localhost \
  -addext subjectAltName=DNS:localhost \
  -keyout proxy/certificados/localhost.key \
  -out proxy/certificados/localhost.crt
```

Todas as etapas rodam dentro de `reservas-producao`, com o `jq` instalado, o Docker Engine 25 ou mais novo e o Compose 2.24 ou mais novo. As variáveis e as duas funções abaixo são definidas uma vez. As datas são três dias úteis no futuro (RN05); troque-as se já passaram.

```bash
P="docker compose -f compose.yaml -f compose.proxy.yaml -f compose.prod.yaml"
B=https://localhost:8443/api/v1; J='Content-Type: application/json'
D1=2026-12-18; D2=2026-12-21; D3=2026-12-22

login() {     # imprime o token de $1 com a senha $2
  jq -nc --arg e "$1" --arg s "$2" '{email: $e, senha: $s}' \
    | curl -sk -H "$J" -d @- $B/auth/login | jq -r .token
}
reserva() {   # o corpo de uma reserva do auditório no dia $1, das 14h às 16h
  jq -nc --arg d "$1" '{salaId: 1, titulo: "Abertura do auditório",
    numeroParticipantes: 150, inicio: "\($d)T14:00:00-03:00",
    fim: "\($d)T16:00:00-03:00"}'
}
```

**1. Testes e imagem.** A suíte inteira antes de qualquer imagem, como o Capítulo 15 decidiu, e a imagem com as três versões sobrescritas da Seção 16.8:

```bash
mvn clean test                      # Tests run: 134, Failures: 0 (24,8 s)
docker build --pull -t reservas:1.0 .
docker image ls reservas:1.0        # 137 MB de conteúdo (135 MB no Cap. 15)
```

**2. Segredos.** Os dois arquivos, com o dono que a imagem fixou para a aplicação (Seção 16.2). Nenhum valor secreto passa pela tela, e, depois do `chown`, só o `root` e o usuário 10001 conseguem lê-los:

```bash
install -d -m 700 segredos backups
(umask 077; openssl rand -base64 24 | tr -d '\n' > segredos/db_senha)
(umask 077; openssl rand -base64 32 | tr -d '\n' > segredos/jwt_segredo)
sudo chown 10001:10001 segredos/* && sudo chmod 400 segredos/*
$P config --quiet && echo "configuração ok"
```

**3. Subida do zero.** A primeira subida de um banco novo, com o administrador pelo *shell*, uma única vez (Seção 15.6). O *hash* é o BCrypt da senha escolhida; o Capítulo 10 mostra como gerá-lo. O *proxy* só sobe com a API pronta:

```bash
read -rs ADMIN_SENHA_HASH            # cole o hash $2y$10$... e Enter
export ADMIN_EMAIL=admin@empresa.example ADMIN_SENHA_HASH
time $P up -d                        # banco, api Healthy, proxy: 10,7 s
$P logs api | grep -c 'Successfully applied 5 migrations'      # 1
unset ADMIN_EMAIL ADMIN_SENHA_HASH
$P up -d                             # recria a api sem as variáveis
$P ps --format '{{.Service}} {{.Status}}'   # api e banco (healthy), proxy Up
```

**4. Segredos fora do `docker inspect`.** Só os caminhos dos arquivos, e as variáveis do administrador vazias:

```bash
docker inspect reservas-api-1 \
  --format '{{range .Config.Env}}{{println .}}{{end}}' \
  | grep -E 'SENHA|SEGREDO'          # só ADMIN_SENHA_HASH=, vazio
docker inspect reservas-api-1 \
  --format '{{range .Mounts}}{{println .Source "->" .Destination}}{{end}}'
                    # .../segredos/db_senha -> /run/secrets/DB_SENHA
                    # .../segredos/jwt_segredo -> /run/secrets/RESERVAS_JWT_SEGREDO
docker exec reservas-api-1 ls -ln /run/secrets/
                    # -r-------- 10001 10001, com 32 e 44 bytes
```

**5. Saúde, porta de gestão e memória.** As sondas respondem na porta interna, o resto do Actuator não, nada de gestão nem de documentação passa pelo nginx (Seção 16.4), e o *heap* segue os 45% da Seção 16.3. O `G` pergunta de dentro da rede da borda, pelo contêiner do *proxy*:

```bash
G="docker exec reservas-proxy-1 curl -s -o /dev/null -w %{http_code}\n"
$G http://api:8081/actuator/health/readiness     # 200
$G http://api:8081/actuator/health/liveness      # 200
$G http://api:8081/actuator/prometheus           # 200
$G http://api:8081/actuator/env                  # 401
$G http://api:8080/actuator/health               # 401
curl -sk -o /dev/null -w '%{http_code}\n' https://localhost:8443/actuator/health
                                                 # 401
curl -sk -o /dev/null -w '%{http_code}\n' https://localhost:8443/v3/api-docs
                                                 # 404
docker exec reservas-api-1 java -XX:+PrintFlagsFinal -version 2>/dev/null \
  | grep ' MaxHeapSize'                          # 243269632, ou seja, 232 MiB
docker inspect reservas-api-1 --format '{{.RestartCount}}'      # 0
```

**6. Elenco.** O auditório e Marina, pelas rotas da API. O auditório é a sala 1, a primeira do banco novo. A senha do administrador é lida sem eco, como o *hash* da etapa 3:

```bash
read -rs SENHA_ADMIN                 # a senha que gerou o hash, e Enter
TA=$(login admin@empresa.example "$SENHA_ADMIN"); unset SENHA_ADMIN
curl -sk -o /dev/null -w '%{http_code}\n' -H "Authorization: Bearer $TA" \
  -H "$J" $B/salas \
  -d '{"nome":"Auditório","capacidade":200,"localizacao":"Térreo"}'   # 201
curl -sk -o /dev/null -w '%{http_code}\n' -H "$J" $B/auth/registrar \
  -d '{"nome":"Marina Souza","email":"marina@empresa.example",
       "senha":"marina-senha-forte-1"}'                               # 201
TM=$(login marina@empresa.example marina-senha-forte-1)
```

**7. A abertura do auditório.** A rajada de 150 reservas pela mesma tarde, e o contador que separa demanda de saturação (Seção 16.6). O `M` lê as métricas pela porta de gestão:

```bash
seq 150 | xargs -P 150 -I{} curl -sk -o /dev/null -w '%{http_code}\n' \
  -H "Authorization: Bearer $TM" -H "$J" -d "$(reserva $D1)" $B/reservas \
  | sort | uniq -c                   # 1 x 201, 149 x 409
M="docker exec reservas-proxy-1 curl -s http://api:8081/actuator/prometheus"
$M | grep -E '^reservas_conflitos|^hikaricp_connections_(max|timeout)'
                                     # max 10.0, timeout_total 0.0
                                     # conflito-de-horario 149.0
                                     # recurso-ocupado 0.0
docker stats --no-stream --format '{{.MemUsage}}' reservas-api-1
                                     # cerca de 340MiB / 512MiB
```

**8. O dia ruim e a correlação.** A trava do auditório presa por 5 segundos, como faria uma manutenção desastrada, enquanto a mesma rajada chega para outro dia. Os `500` são o objetivo: o `requestId` de um deles leva ao *log* do nginx e ao evento da API (Seções 16.5 e 16.6). A divisão das respostas varia de uma execução para outra; importa que apareçam os `500` e os `409 recurso-ocupado`.

```bash
$P exec -T banco psql -U reservas -d reservas -c "BEGIN;
  SELECT id FROM salas WHERE id = 1 FOR UPDATE;
  SELECT pg_sleep(5); COMMIT;" > /dev/null &
sleep 0.5
mkdir -p respostas
seq 150 | xargs -P 150 -I{} curl -sk -o respostas/{}.json \
  -H "Authorization: Bearer $TM" -H "$J" -d "$(reserva $D2)" $B/reservas
wait
jq -r '.type // "criada" | sub(".*/"; "")' respostas/*.json | sort | uniq -c
                     # 18 conflito-de-horario, 1 criada,
                     # 122 erro-interno (500), 9 recurso-ocupado
$M | grep -E 'recurso-ocupado|^hikaricp_connections_timeout'
                     # os dois sinais de saturação saíram do zero
ID=$(jq -r 'select(.status == 500) | .requestId' respostas/*.json | head -1)
$P logs proxy | grep "$ID"           # ... 500 3.872 id=<ID>
$P logs api --no-log-prefix | grep "$ID" | jq -r '.message, .error.type'
                     # Falha fora do Spring MVC
                     # ...CannotCreateTransactionException
$P logs api --no-log-prefix | grep '^{' | jq -r .log.logger \
  | grep -c SqlExceptionHelper       # 0: nenhum registro do Hibernate
```

**9. Limite de tentativas.** Vinte senhas erradas no mesmo instante, e a senha certa logo depois (Seção 16.7). Comece pelo menos um minuto depois da etapa 6, que também usou as rotas de autenticação, para o balde estar vazio:

```bash
seq 20 | xargs -P 20 -I{} curl -sk -o /dev/null -w '%{http_code}\n' \
  -H "$J" $B/auth/login \
  -d '{"email":"marina@empresa.example","senha":"chute-errado-0000"}' \
  | sort | uniq -c                   # 6 x 401, 14 x 429
curl -sk $B/auth/login -H "$J" \
  -d '{"email":"marina@empresa.example","senha":"marina-senha-forte-1"}' \
  | jq -r .type      # .../problemas/muitas-requisicoes, para a senha certa
```

**10. Parada graciosa e queda do banco.** Primeiro, uma reserva presa na trava por 2 segundos no instante do `stop`: ela termina, e a parada não espera os 35 segundos (Seção 16.3). Depois, o banco sai do ar com a API ligada, e as duas sondas discordam (Seção 16.4). A função `espera` aguarda o estado de saúde pedido:

```bash
espera() { until $P ps api --format '{{.Status}}' | grep -q "($1)"; do
  sleep 1; done; }
$P exec -T banco psql -U reservas -d reservas -c "BEGIN;
  SELECT id FROM salas WHERE id = 1 FOR UPDATE;
  SELECT pg_sleep(2); COMMIT;" > /dev/null &
sleep 0.3
curl -sk -o /dev/null -w 'em andamento: %{http_code}\n' \
  -H "Authorization: Bearer $TM" -H "$J" -d "$(reserva $D3)" $B/reservas &
sleep 0.3
time $P stop api                     # 1,8 s
wait                                 # em andamento: 201
docker inspect reservas-api-1 --format '{{.State.ExitCode}}'      # 143
curl -sk $B/salas | jq -r .type      # .../problemas/servico-indisponivel
$P start api && time espera healthy  # 8,9 s

$P stop banco
$G http://api:8081/actuator/health/readiness     # 503
$G http://api:8081/actuator/health/liveness      # 200
curl -sk -o /dev/null -w '%{http_code} em %{time_total} s\n' \
  -H "Authorization: Bearer $TM" $B/salas         # 500 em 3,06 s
time espera unhealthy                            # cerca de 33 s
docker inspect reservas-api-1 --format '{{.RestartCount}}'      # 0
$P start banco && time espera healthy            # 9,9 s, sem reinício
```

**11. Higiene dos *logs*.** Depois de tudo isso, nenhuma credencial, nenhum *token* e nenhum e-mail no *log* da API (Seção 16.5). A primeira contagem é o controle: se ela não passar de zero, a busca está errada, e os zeros seguintes não significam nada.

```bash
$P logs api --no-log-prefix > api.log
grep -c 'Started ReservasApplication' api.log   # controle: 2, uma por partida
for p in eyJ Bearer @empresa.example chute-errado senha-forte-1 \
         "$(sudo cat segredos/db_senha)" "$(sudo cat segredos/jwt_segredo)"; do
  grep -c -F -- "$p" api.log                    # 0 em todos
done
```

**12. *Backup* restaurado.** A cópia, a restauração em um banco descartável e sem rede, e as conferências da Seção 16.8, até a reserva sobreposta recusada pela cópia:

```bash
time $P exec -T banco pg_dump -U reservas -d reservas --format=custom \
  > backups/reservas-$(date +%F).dump                 # 0,22 s, 14 kB
docker run -d --name restauracao --network none \
  -e POSTGRES_PASSWORD=descartavel -e POSTGRES_USER=reservas \
  -e POSTGRES_DB=reservas postgres:16-alpine
until docker exec restauracao pg_isready -h localhost -q; do sleep 1; done
docker exec -i restauracao pg_restore -U reservas -d reservas \
  --no-owner --exit-on-error < backups/reservas-$(date +%F).dump
C="select count(*) from reservas; select max(version) from flyway_schema_history;"
$P exec -T banco psql -U reservas -d reservas -Atc "$C"    # original: 3 e 5
docker exec restauracao psql -U reservas -d reservas -Atc "$C
  select conname from pg_constraint where contype = 'x';"
                        # cópia: 3, 5 e ex_reservas_sem_sobreposicao
docker exec restauracao psql -U reservas -d reservas -c "
  insert into reservas (usuario_id, sala_id, titulo, numero_participantes,
                        inicio, fim, status, criado_em, atualizado_em)
  select usuario_id, sala_id, 'Cópia sobreposta', numero_participantes,
         inicio, fim, status, now(), now()
  from reservas where status = 'CONFIRMADA' limit 1"
                        # ERROR: ... violates exclusion constraint
                        # "ex_reservas_sem_sobreposicao"
docker rm -f restauracao
```

Se todas as etapas produziram os resultados dos comentários, a lista de prontidão da Seção 16.1 está respondida com provas, e não com promessas. Dois procedimentos da Seção 16.8 ficam fora do roteiro porque se repetem ao longo da vida do sistema, e não a cada subida: a troca de um segredo e a varredura da imagem. Os comandos estão na própria seção.

Para desfazer o ensaio: `$P down -v`, e depois apague a pasta `reservas-producao` com `sudo`, porque os segredos pertencem ao usuário 10001.
