# Roteiro de Verificação de Produção do Capítulo 14

> Este é o texto integral do roteiro da Seção 14.7 do livro, que traz só a tabela das doze etapas. As remissões a seções ("Seção 14.3") são às seções do livro. A etapa 1 roda na pasta [`projeto/`](../../projeto/); as demais, no servidor, na pasta que recebeu os arquivos de produção.

As seções anteriores mostraram cada decisão com a sua medição. Este roteiro as reúne em uma sequência única, do projeto testado ao sistema em produção simulada, para que qualquer pessoa do time (ou quem lê) confirme no próprio servidor o que o capítulo afirmou. Cada etapa diz, no comentário, o resultado esperado. As etapas usam quatro variáveis de *shell*, definidas uma vez:

```bash
P="docker compose -f compose.yaml -f compose.proxy.yaml -f compose.prod.yaml"
S=https://localhost:8443; B=$S/api/v1
R='{"salaId":1,"titulo":"Evento de fim de ano","numeroParticipantes":150,'
R+='"inicio":"2026-12-18T14:00:00-03:00","fim":"2026-12-18T16:00:00-03:00"}'
```

**1. Testes e imagem.** A suíte inteira antes de qualquer imagem, como o Capítulo 13 decidiu, e a imagem com as dependências novas:

```bash
mvn clean test                      # Tests run: 134, Failures: 0 (~30 s)
docker build --pull -t reservas:1.0 .
docker image ls reservas:1.0        # 137MB de conteúdo (133MB no Cap. 13)
```

**2. Servidor e segredos.** Os arquivos de produção e os dois segredos, com as permissões da Seção 14.1. Nenhum valor secreto passa pela tela:

```bash
cd /srv/reservas    # compose.yaml, compose.proxy.yaml, compose.prod.yaml,
                    # proxy/nginx.conf e proxy/certificados/
install -d -m 700 segredos backups
(umask 077; openssl rand -base64 24 > segredos/db_senha)
(umask 077; openssl rand -base64 32 > segredos/jwt_segredo)
sudo chown 10001:10001 segredos/* && sudo chmod 400 segredos/*
$P config --quiet && echo "configuração ok"
```

**3. Subida do zero.** A primeira subida de um banco novo, com o administrador pelo *shell*, uma única vez (Seções 13.5 e 14.1). O *proxy* só sobe com a API pronta:

```bash
read -rs ADMIN_SENHA_HASH            # cole o hash $2y$10$... e Enter
export ADMIN_EMAIL=admin@empresa.example ADMIN_SENHA_HASH
$P up -d                             # banco Healthy, api Healthy, proxy
unset ADMIN_EMAIL ADMIN_SENHA_HASH
$P up -d                             # recria a api sem as variáveis
$P ps --format '{{.Service}} {{.Status}}'     # api e banco (healthy)
```

**4. Segredos fora do `docker inspect`.** Só os caminhos dos arquivos, e as variáveis do administrador vazias:

```bash
docker inspect reservas-api-1 \
  --format '{{range .Config.Env}}{{println .}}{{end}}' \
  | grep -E 'SENHA|SEGREDO'          # só ADMIN_SENHA_HASH=, vazio
docker inspect reservas-api-1 \
  --format '{{range .Mounts}}{{println .Source .Destination}}{{end}}'
                                     # segredos/* -> /run/secrets/*
docker exec reservas-api-1 ls -ln /run/secrets/   # -r-------- 10001
```

**5. Saúde e porta de gestão.** As sondas respondem na porta interna, o resto do Actuator não, e nada de gestão nem de documentação na porta pública (Seção 14.3):

```bash
G="docker exec reservas-proxy-1 curl -s -o /dev/null -w %{http_code}\n"
$G http://api:8081/actuator/health/readiness     # 200
$G http://api:8081/actuator/health/liveness      # 200
$G http://api:8081/actuator/prometheus           # 200
$G http://api:8081/actuator/env                  # 401
curl -sk -o /dev/null -w '%{http_code}\n' $S/actuator/health        # 401
curl -sk -o /dev/null -w '%{http_code}\n' $S/v3/api-docs            # 404
docker inspect reservas-api-1 --format '{{.RestartCount}}'          # 0
```

**6. Elenco.** O auditório e Marina, pelas rotas da API:

```bash
login() { curl -sk -H 'Content-Type: application/json' \
  -d "{\"email\":\"$1\",\"senha\":\"$2\"}" $B/auth/login | jq -r .token; }
TA=$(login admin@empresa.example 'a-senha-do-hash')
curl -sk -o /dev/null -w '%{http_code}\n' -H "Authorization: Bearer $TA" \
  -H 'Content-Type: application/json' $B/salas \
  -d '{"nome":"Auditório","capacidade":200,"localizacao":"Térreo"}'  # 201
curl -sk -o /dev/null -w '%{http_code}\n' $B/auth/registrar \
  -H 'Content-Type: application/json' -d '{"nome":"Marina",
  "email":"marina@empresa.example","senha":"marina-senha-forte-1"}' # 201
TM=$(login marina@empresa.example marina-senha-forte-1)
```

**7. A abertura do auditório e a métrica do domínio.** A rajada de 150 reservas, e o contador que separa demanda de saturação (Seção 14.5):

```bash
seq 150 | xargs -P 150 -I{} curl -sk -o /dev/null -w '%{http_code}\n' \
  -H "Authorization: Bearer $TM" -H 'Content-Type: application/json' \
  -d "$R" $B/reservas | sort | uniq -c       # 1 x 201, 149 x 409
docker exec reservas-proxy-1 curl -s http://api:8081/actuator/prometheus \
  | grep -E '^reservas_conflitos|^hikaricp_connections_(max|timeout)'
                         # conflito-de-horario 149.0, recurso-ocupado 0.0
                         # max 10.0, timeout_total 0.0
```

**8. Correlação.** Um `500` provocado de propósito: a trava do auditório presa por 5 segundos enquanto 30 reservas chegam. O `requestId` de uma resposta leva ao *log* do nginx e ao evento da API (Seção 14.4):

```bash
$P exec -T banco psql -U reservas -d reservas -c "BEGIN;
  SELECT id FROM salas WHERE id = 1 FOR UPDATE;
  SELECT pg_sleep(5); COMMIT;" > /dev/null &
sleep 0.5
R2=${R//12-18/12-21}                         # outro dia, mesmo horário
seq 30 | xargs -P 30 -I{} curl -sk -o r.{}.json \
  -H "Authorization: Bearer $TM" -H 'Content-Type: application/json' \
  -d "$R2" $B/reservas
ID=$(jq -r 'select(.status == 500) | .requestId' r.*.json | head -1)
$P logs proxy | grep "$ID"                   # ... 500 3.0 id=<ID>
$P logs api --no-log-prefix | grep "$ID" \
  | jq -r '.message, .error.type'      # Falha fora do Spring MVC (ou
                                       # Falha não tratada) e a exceção
$P logs api --no-log-prefix | grep '^{' | jq -r .log.logger \
  | grep -c SqlExceptionHelper         # 0: nenhum registro próprio
```

**9. Limite de tentativas.** Vinte senhas erradas no mesmo instante, e o corpo do `429` (Seção 14.6). Comece pelo menos um minuto depois da etapa 6, que também usou as rotas de autenticação, para o balde estar vazio:

```bash
seq 20 | xargs -P 20 -I{} curl -sk -o /dev/null -w '%{http_code}\n' \
  -H 'Content-Type: application/json' $B/auth/login \
  -d '{"email":"marina@empresa.example","senha":"chute-errado"}' \
  | sort | uniq -c                           # 6 x 401, 14 x 429
curl -sk $B/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"x@y.example","senha":"z"}' | jq -r .type
                         # .../problemas/muitas-requisicoes
```

**10. Parada graciosa.** Uma reserva presa na trava por 2 segundos no instante do `stop`: ela termina, e a parada não espera os 35 segundos (Seção 14.2):

```bash
$P exec -T banco psql -U reservas -d reservas -c "BEGIN;
  SELECT id FROM salas WHERE id = 1 FOR UPDATE;
  SELECT pg_sleep(2); COMMIT;" > /dev/null &
sleep 0.3
R3=${R//12-18/12-22}
curl -sk -o /dev/null -w 'em andamento: %{http_code}\n' \
  -H "Authorization: Bearer $TM" -H 'Content-Type: application/json' \
  -d "$R3" $B/reservas &
sleep 0.3
time $P stop api                             # ~2 s
wait                                         # em andamento: 201
docker inspect reservas-api-1 --format '{{.State.ExitCode}}'   # 143
curl -sk -o /dev/null -w '%{http_code}\n' $B/salas             # 503
$P start api
```

**11. Higiene dos *logs*.** Depois de tudo isso, nenhuma credencial, nenhum *token* e nenhum e-mail no *log* da API (Seção 14.4):

```bash
$P logs api --no-log-prefix > api.log
for p in eyJ Bearer @empresa.example chute-errado senha-forte-1 \
         "$(cat segredos/db_senha)" "$(cat segredos/jwt_segredo)"; do
  grep -c -F -- "$p" api.log                 # 0 em todos
done
```

**12. *Backup* restaurado.** O `pg_dump` e a restauração em um banco descartável, com as conferências da Seção 14.6:

```bash
$P exec -T banco pg_dump -U reservas -d reservas --format=custom \
  > backups/reservas-$(date +%F).dump
docker run -d --name restauracao --network none \
  -e POSTGRES_PASSWORD=descartavel -e POSTGRES_USER=reservas \
  -e POSTGRES_DB=reservas postgres:16-alpine
until docker exec restauracao pg_isready -h localhost -q; do sleep 1; done
docker exec -i restauracao pg_restore -U reservas -d reservas \
  --no-owner --exit-on-error < backups/reservas-$(date +%F).dump
docker exec restauracao psql -U reservas -d reservas -Atc \
  "select count(*) from reservas;
   select conname from pg_constraint where contype = 'x';"
                         # as mesmas contagens; ex_reservas_sem_sobreposicao
docker rm -f restauracao
```

Se todas as etapas produziram os resultados dos comentários, a lista de prontidão está respondida com provas, e não com promessas.
