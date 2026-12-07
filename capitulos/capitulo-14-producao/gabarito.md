# Gabarito do Capítulo 14 — Preparando para o Mundo Real

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

As respostas usam a configuração por ambiente e os segredos da Seção 14.1, a memória, o _pool_ e a parada da Seção 14.2, as sondas da Seção 14.3, os _logs_ da Seção 14.4, as métricas da Seção 14.5 e a operação da Seção 14.6. Os números foram medidos na pilha de produção simulada do capítulo (servidor de 4 núcleos, 512 MB por contêiner, nginx com TLS). Algumas medições foram feitas para este gabarito, fora do capítulo: o _heap dump_ na falha de memória, com o diretório de trabalho da imagem e com um diretório gravável (Pergunta 1); a troca da senha do banco na ordem errada, seguida da correção (Pergunta 3); e o silêncio da duplicata do Tomcat (Próximos Passos, _Logs_).

### Pergunta 1 — O _heap_ que "sobra"

A pergunta parece de economia, e é sobre quem mede a memória de um processo. A lição: **o limite do contêiner é aplicado ao processo inteiro, no pior caso, e não ao _heap_ do dia a dia**.

**a) O pior caso.**

Com 75%, o _heap_ pode chegar a 384 MiB. O NMT da Seção 14.2 mostrou 219 MB vivendo fora do _heap_ (Metaspace 85, Code 36, Symbol 35, Thread 25, Class 16, Shared 12 e o resto), praticamente fixos para esta aplicação e crescendo um pouco com as _threads_. A soma passa de 600 MiB, acima dos 512 do limite. Sob a carga normal, o coletor esvazia o _heap_ antes do máximo, e nada acontece; no dia em que a carga for maior do que nunca, o RSS passa do limite, e o _kernel_ mata a JVM com `SIGKILL`. Não é previsão: foi o que a Seção 14.2 mediu com o _heap_ inteiro tocado na partida.

```text
$ docker inspect reservas-api-1 --format \
    'oom={{.State.OOMKilled}} exit={{.State.ExitCode}} {{.RestartCount}}'
oom=true exit=137 4                       # 4 reinícios em cerca de 1 min
```

Os três campos contam a história: `State.OOMKilled` verdadeiro, `State.ExitCode` 137 (128 + 9, o `SIGKILL`) e o `RestartCount` crescendo, porque a política `unless-stopped` sobe a API de novo. O _log_ da aplicação não tem nenhuma linha sobre a morte, porque a JVM não soube dela. Nas métricas, o sinal é indireto: a série `jvm_memory_used_bytes{area="heap"}` sobe até perto do máximo e **some**, porque o processo que a expunha deixou de existir; um coletor de métricas registra a falha da coleta. A medida direta é a do contêiner, `docker stats` (`MemUsage` encostado em 512 MiB), e não a da JVM.

**b) Por que o _heap_ usado não decide.**

O painel mostra 118 MB de _heap_ usados **depois** de cada coleta, numa carga conhecida. O limite não olha para isso, e sim para o RSS, que tem duas partes que o número do painel não mostra. A primeira é a memória que o _heap_ já tocou: a JVM pede páginas ao sistema à medida que o _heap_ cresce e raramente as devolve quando o coletor libera objetos, então o RSS acompanha o maior tamanho que o _heap_ já teve, e não o atual. A segunda são os 219 MB de fora do _heap_, que nenhuma métrica de _heap_ inclui. A decisão é uma conta de pior caso: o máximo do _heap_ mais o que vive fora dele, abaixo do limite, com folga. Com 45%, essa conta deu 475,1 MiB depois das rajadas, com o _heap_ inteiro tocado. O "que sobra" do _heap_ não é desperdício; é o espaço com que o coletor trabalha.

**c) O arquivo do `HeapDumpOnOutOfMemoryError`.**

A opção grava um _heap dump_ quando a JVM lança um `OutOfMemoryError`, e um _heap dump_ é a memória inteira de objetos: na Seção 14.1, 82 MB com a senha do banco e o segredo dos _tokens_, duas vezes cada, em texto. Medido para este gabarito, com um programa que esgota um _heap_ de 16 MB e uma senha no ambiente, rodando como o usuário 10001 da imagem:

```text
# sem HeapDumpPath, no diretório de trabalho /app (dono: root)
Dumping heap to java_pid11.hprof ...
Unable to create java_pid11.hprof: Permission denied

# com -XX:HeapDumpPath=/tmp/dumps.hprof e -XX:+ExitOnOutOfMemoryError
Dumping heap to /tmp/dumps.hprof ...
Heap dump file created [14193943 bytes in 0.025 secs]
Terminating due to java.lang.OutOfMemoryError: Java heap space
$ grep -c -a segredo-q1-xyz /tmp/dumps.hprof
2
```

Três fatos saem daí. O primeiro: com a imagem do livro, a opção sozinha **não grava nada**, porque o diretório de trabalho `/app` é do `root` (Capítulo 13), e a investigação que o colega queria não aconteceria. O segundo: com um caminho gravável, o arquivo sai antes de o `ExitOnOutOfMemoryError` terminar a JVM, com modo 600 e dono 10001, e com os segredos dentro. O terceiro, e mais importante para a proposta: com 75%, a falha provável nem é um `OutOfMemoryError`. É o `OOMKilled` do item (a), que o _kernel_ executa sem avisar a JVM, e nenhum _dump_ é gravado.

Se a opção for usada (com 45%, em que a falha de memória passa a ser da JVM), os cuidados são os de um segredo: `-XX:HeapDumpPath` num volume próprio, com permissão só para o usuário do processo e espaço para o tamanho máximo do _heap_; o arquivo nunca sai do servidor sem cifra, nunca é anexado a um chamado e é apagado depois da investigação; e o `/tmp` do contêiner não serve como destino, porque some quando o contêiner é recriado, e o _dump_ de uma falha costuma ser procurado depois de uma atualização.

### Pergunta 2 — A sonda que reinicia tudo

A pergunta é sobre o que um reinício resolve. A lição: **reiniciar só ajuda quando o defeito está no processo; uma dependência fora do ar se trata tirando tráfego, e não matando quem espera por ela**.

**a) As três réplicas durante a manutenção.**

Com o banco dentro da _liveness_, as três réplicas veem a mesma coisa no mesmo instante: a rota responde `503`, porque o indicador `db` está `DOWN`. Depois de três falhas seguidas, cerca de 30 segundos depois do início da manutenção, o orquestrador mata as três, quase juntas. Cada uma tenta subir de novo, e a partida depende do banco: o Flyway precisa de uma conexão antes de o contexto ficar pronto. A Pergunta 3 mediu exatamente esse caminho, com outra causa: `Unable to obtain connection from database`, contexto cancelado, processo saindo com código 1. O orquestrador entra no seu laço de reinícios, com intervalos que dobram (no Kubernetes, até 5 minutos entre tentativas). Durante os dois minutos, não há nenhuma réplica no ar, e cada cliente recebe o erro do balanceador, em vez dos `500` de 3,1 segundos medidos na Seção 14.2.

No minuto seguinte à volta do banco, o sistema não volta junto. Cada réplica só tenta de novo quando o seu intervalo vence, que pode estar longe; as que sobem, sobem frias, sem o código compilado pelo JIT (a primeira rajada da Seção 14.5 foi cerca de oito vezes mais lenta que as seguintes), e todas abrem o _pool_ e validam as migrações ao mesmo tempo. Uma queda de dois minutos de uma dependência virou uma indisponibilidade mais longa, causada pela aplicação. Com as sondas certas, a medição da Seção 14.3 mostra o contrário: a API ficou viva, fora do tráfego, com 0 reinícios, e voltou a ficar pronta 10 segundos depois do banco, aquecida.

**b) A rota de cada sonda.**

- **_Liveness_:** `/actuator/health/liveness`, cujo grupo padrão só contém o estado de vida da aplicação. Falha quando o processo está num estado do qual não sai sozinho, e reiniciar resolve.
- **_Readiness_:** `/actuator/health/readiness`, com o grupo `readinessState,db` da Seção 14.3. Falha quando a réplica não consegue atender agora, e o orquestrador só a tira do balanceamento; reiniciar não resolveria, porque o problema não está nela.

O banco entra só na _readiness_ porque a pergunta que ele responde é "consigo atender?", e não "estou quebrado?". Em um orquestrador, uma terceira sonda, a de partida (_startup_), protege a _liveness_ durante os segundos da partida; os detalhes estão nos Próximos Passos.

**c) Por que o Docker não reinicia.**

O Docker **nunca** reinicia um contêiner `unhealthy`. A política `restart:` age quando o processo **termina**; o estado de saúde serve ao `depends_on`, ao `docker compose ps` e às ferramentas de monitoramento. A Seção 14.3 mediu: banco fora, API `unhealthy` em 35 segundos, `RestartCount` 0. Se o _healthcheck_ do Compose apontasse para `/actuator/health`, que inclui o banco, o efeito seria o mesmo da _readiness_: um contêiner marcado como `unhealthy`, e nada além. O mesmo engano só causa reinícios quando alguém age sobre a saúde: um orquestrador, ou uma ferramenta acrescentada ao Docker para reiniciar contêineres `unhealthy`. É por isso que o erro costuma aparecer só na migração, e por isso a rota de cada sonda é escolhida antes dela.

### Pergunta 3 — A senha do banco trocada na ordem errada

A pergunta é sobre quem guarda cada cópia de um segredo. A lição: **um segredo com dois guardiões só pode ser trocado na ordem em que os dois continuam concordando**.

**a) O banco, a API, o _log_ e a sonda.**

Medido para este gabarito, na pilha de produção, com um arquivo `segredos/db_senha` novo (instalado com dono 10001 e modo 400) e `docker compose ... restart banco api`. O banco reinicia e ignora o arquivo: o volume já tem um banco, e o _script_ de entrada da imagem só lê o `POSTGRES_PASSWORD_FILE` na inicialização de um volume vazio.

```text
$ docker logs reservas-banco-1 2>&1 | grep -i skipping
PostgreSQL Database directory appears to contain a database; Skipping
initialization
```

A senha do banco continua a antiga. A API sobe, lê a senha nova pelo `configtree:` e tenta migrar. O _log_ ECS mostra o motivo em cada tentativa, e o do banco, a recusa:

```text
api:   "message":"Exception encountered during context initialization
       ... Unable to obtain connection from database: FATAL: password
       authentication failed for user \"reservas\" ..."
banco: FATAL:  password authentication failed for user "reservas"
```

O contexto do Spring é cancelado, e o processo sai com código 1. A sonda de _readiness_ nem chega a responder: a porta de gestão só abre quando o contexto fica pronto, e ele nunca fica. O _healthcheck_ falha, e o contêiner aparece alternando entre `starting`, `restarting` e `unhealthy`. Pelo nginx, cada requisição recebeu `503 servico-indisponivel` em 1 a 2 segundos, o bloco `@indisponivel` da Seção 14.6, com `Retry-After: 10`. Os clientes não viram um erro da aplicação, viram uma API fora do ar.

**b) O `RestartCount`.**

```text
21:34:57 running    0 rc=1 starting
21:35:07 running    0 rc=3 starting
21:35:17 restarting 1 rc=5 unhealthy
21:35:32 restarting 1 rc=7 unhealthy
21:35:52 restarting 1 rc=8 unhealthy        # ~1 min depois do restart
```

O contador chegou a 8 em cerca de um minuto, com intervalos cada vez maiores. É a política `unless-stopped` fazendo o que promete: o processo terminou, e ela o sobe de novo, com o mesmo arquivo errado, para sempre. É o laço de reinícios que a Seção 14.3 descreveu para as falhas de configuração. Uma medição deste gabarito acrescenta um cuidado: **um `docker compose restart` manual zera o contador**. Depois da correção do item (c), o `RestartCount` voltou a 0. Quem tenta "mais um reinício" para ver se resolve apaga a evidência; o histórico fica no _log_.

**c) A ordem correta.**

1. Gerar a senha nova num arquivo temporário (`umask 077; openssl rand -base64 24`).
2. Mudar a senha **no banco**, com o `psql`, sem que ela passe pela linha de comando: `\password reservas` numa sessão interativa (`docker compose ... exec banco psql -U reservas -d reservas`), que pede o valor duas vezes e envia só o _hash_. Um `ALTER ROLE ... PASSWORD '...'` dentro de `-c` deixa a senha visível no `ps` do contêiner enquanto o comando roda.
3. Instalar o arquivo novo com dono 10001 e modo 400 e trocá-lo com `mv`, atômico.
4. Reiniciar **só a API** (`restart api`); o banco não precisa reiniciar, porque a senha nova vale para as próximas conexões.

Na medição, o `ALTER ROLE` com a senha que já estava no arquivo, seguido do `restart api`, deixou a API `healthy` em 8,8 segundos, com o `RestartCount` em 0 e a API respondendo `401` a uma requisição sem _token_ (de novo, a aplicação). Entre os passos 2 e 4, a API em execução continua funcionando com as conexões que já abriu, mas qualquer conexão nova do _pool_ falharia com a senha antiga; a janela entre os dois passos deve ser de segundos.

A rotação do segredo dos _tokens_ não pede o mesmo cuidado porque ele tem **um** guardião: a API, que assina e verifica com o mesmo valor. Não existe uma segunda cópia, inicializada uma vez, que precise concordar com a nova. Basta o arquivo novo e o `restart` da Seção 14.6, e a consequência é conhecida: os _tokens_ antigos passam a receber `401`, e todos fazem _login_ de novo. Com várias réplicas, os guardiões passam a ser várias, e o cuidado volta (Pergunta 4).

### Pergunta 4 — A segunda réplica

A pergunta é sobre o que muda quando um processo vira vários. A lição: **réplicas multiplicam a capacidade do que é independente, e não aceleram o que disputa a mesma linha do banco**.

**a) A conta e a abertura do auditório.**

```text
  réplicas da API x maximum-pool-size  +  conexões de operação
                                       <=  max_connections - 3
  3 x 10 + ~5   =   35  <=  97                  (folga confortável)
```

A conta fecha com folga. A abertura do auditório, porém, não ficaria mais rápida. As 150 reservas querem a trava da **mesma linha** da tabela `salas`, e três réplicas com 10 conexões cada colocam, do ponto de vista do banco, 30 transações na fila dessa linha, exatamente o que o _pool_ de 30 da Seção 14.5 fez: p95 de 1,21, 0,18, 0,18 e 0,11 segundo, contra 1,03, 0,13, 0,21 e 0,11 com uma réplica de 10, diferenças menores que o ruído entre rajadas. No dia ruim, com a trava presa por 5 segundos, o _pool_ maior trocou `500` por `409 recurso-ocupado`, sem mudar a latência. Pela Lei de Little, o que limita a vazão é o tempo de posse da trava (menos de 2 ms por transação), e ele não muda com o número de réplicas.

Duas coisas mudam, e não são velocidade. Depois de uma atualização, são **três** JVMs frias, e a primeira rajada custa cerca de oito vezes mais em cada uma; o aquecimento antes das 9h passa a ser por réplica. E os _logins_ só ganham vazão se as réplicas estiverem em máquinas diferentes: o BCrypt ocupa um núcleo inteiro, e três réplicas no mesmo servidor de 4 núcleos continuam limitadas aos ~46 _logins_ por segundo da Seção 14.1.

**b) As decisões que precisam ser revistas.**

- **Percentis:** os p95 e p99 são calculados em cada réplica e não se somam; a média dos três p95 não é o p95 do sistema. Cada réplica passa a expor um histograma (`percentiles-histogram`), e o percentil é calculado no Prometheus sobre a soma (`histogram_quantile`); a regra de alerta de latência da Seção 14.5 muda junto. Os contadores, como `reservas_conflitos_total`, somam sem problema.
- **Limite de taxa:** com um único nginx na frente, nada muda, porque a zona vive nele. Com vários nginx, cada um tem a sua, e o limite efetivo se multiplica (Seção 14.6).
- **Parada:** a atualização passa a ser uma de cada vez, e os 10 segundos de `503` da réplica única desaparecem, desde que o nginx pare de mandar tráfego para a réplica que está parando. O nginx aberto só tem verificação passiva (`max_fails`, `fail_timeout`): ele percebe a réplica parada quando uma conexão falha. A ordem segura é subir a réplica nova, esperar o `healthy`, e só então parar a antiga.
- **Rotação do segredo dos _tokens_:** durante uma troca réplica a réplica, convivem réplicas com o segredo antigo e com o novo, e um _token_ emitido por uma é recusado pela outra (`401` aleatório, conforme a réplica que atende). Ou todas reiniciam juntas, com a indisponibilidade de antes, ou o sistema passa a aceitar duas chaves com o identificador `kid` (Apêndice B, Capítulo 9). É o caso de "vários guardiões" da Pergunta 3.
- **`X-Request-Id`:** continua único, porque nasce no nginx. A busca, porém, passa a percorrer três _logs_, e cada evento precisa dizer de qual réplica veio: o campo `service.node` do ECS, vazio no capítulo, recebe o nome da réplica, e a coleta junta os _logs_ num lugar só.
- **O que não muda:** a autenticação _stateless_ do Capítulo 9 dispensa afinidade de sessão (qualquer réplica atende qualquer _token_); a trava e a V5 continuam valendo entre réplicas, porque vivem no banco; e o Flyway das três partidas simultâneas serializa as migrações com uma trava no próprio PostgreSQL.

**c) O `POST` repetido em outra réplica.**

Quando uma réplica falha no meio de uma requisição, o nginx pode reenviá-la a outra (`proxy_next_upstream`). Para um `GET`, é seguro. Para um `POST /reservas` que **já foi enviado**, não: a primeira réplica pode ter confirmado a transação e morrido antes de responder, e o nginx não tem como saber. Desde a versão 1.9.13, o nginx não repete métodos não idempotentes (`POST`, `PATCH`) depois de enviá-los, a menos que a configuração acrescente `non_idempotent`; o certo é manter esse padrão, e repetir só falhas de conexão, em que nada foi enviado.

Se repetisse, o desenho do Capítulo 11 garantiria os dados, e não a resposta. A segunda tentativa travaria a sala, encontraria a reserva que a primeira acabou de gravar e responderia `409 conflito-de-horario`; se as duas corressem ao mesmo tempo, a trava as poria em fila, e a V5 recusaria qualquer sobreposição que escapasse. Não haveria _double booking_. Haveria, sim, um cliente informado de um conflito com a própria reserva, a mesma experiência errada de um sistema certo que a Pergunta 4 do Capítulo 13 descreveu. A forma de tornar a criação segura para repetir é uma chave de idempotência enviada pelo cliente, uma evolução de contrato que o livro não adota.

### Próximos Passos de Evolução

#### Observabilidade

- **Prometheus e Grafana no Compose.** As métricas do capítulo foram lidas à mão; sem um coletor, não existe histórico nem alerta. Um serviço `prometheus` na rede da borda lê `api:8081/actuator/prometheus` a intervalos fixos e guarda as séries; as regras de alerta da Seção 14.5 vão para um arquivo de regras, e o Alertmanager decide quem é avisado. O Grafana desenha o painel da abertura do auditório a partir das mesmas consultas.

  ```yaml
  # compose.observabilidade.yaml (sobreposição)
  services:
    prometheus:
      image: prom/prometheus
      volumes:
        - ./observabilidade/prometheus.yml:/etc/prometheus/prometheus.yml:ro
      networks:
        - borda
  ```

  ```yaml
  # observabilidade/prometheus.yml
  scrape_configs:
    - job_name: reservas
      metrics_path: /actuator/prometheus
      scrape_interval: 15s
      static_configs:
        - targets: ["api:8081"]
  ```

  A linguagem de consultas, o PromQL, tem três ideias que bastam para começar: `rate(contador[1m])` transforma um contador em taxa por segundo; `sum by (tipo) (...)` agrega séries de várias réplicas; e `histogram_quantile(0.95, sum by (le) (rate(..._bucket[5m])))` calcula um percentil a partir de um histograma. O próprio Prometheus expõe a série `up`, que vale 0 quando a coleta falha: é o alarme da API que morreu sem deixar métrica (Pergunta 1).
- **Histogramas no lugar dos percentis calculados na aplicação.** Com mais de uma réplica, `management.metrics.distribution.percentiles-histogram.http.server.requests: true` faz cada réplica expor contagens por faixa de tempo, somáveis; os percentis passam a ser calculados no Prometheus. O custo é de séries: dezenas de faixas por combinação de método, rota e _status_. `minimum-expected-value` e `maximum-expected-value` limitam as faixas ao intervalo que importa (de 5 ms a 5 s, para esta API).
- **Rastreamento distribuído com OpenTelemetry.** Quando o sistema tiver mais de um serviço, o `requestId` evolui para um _trace id_. O Micrometer Tracing com a ponte do OpenTelemetry (`micrometer-tracing-bridge-otel` e um exportador OTLP) cria um _span_ por etapa (o filtro, o controlador, cada consulta) e propaga o cabeçalho padrão `traceparent` (W3C). O contrato não precisa mudar: o `IdDaRequisicaoFilter` pode usar o _trace id_ como valor do `requestId`, e o nginx, com o módulo do OpenTelemetry, passa a iniciar o rastreamento na borda. O coletor (Jaeger, Tempo ou Zipkin) mostra a árvore de tempo que o identificador simples não mostra: quanto da requisição de 3,009 segundos da Seção 14.4 foi espera no _pool_.
- **Métricas de tempo de posse da trava.** O capítulo estimou o tempo de posse (menos de 2 ms) a partir das rajadas. Um `Timer` do Micrometer em volta da seção crítica do `ReservaService`, do `buscarComBloqueio` ao _commit_, transforma a estimativa em série; o registro precisa ficar fora do domínio, numa _Observation_ ou num aspecto, pelo mesmo motivo do contador da Seção 14.5.

#### Segredos

- **Cofre de segredos.** HashiCorp Vault, AWS Secrets Manager ou Azure Key Vault guardam os valores cifrados, registram cada leitura e automatizam a rotação. O Spring Cloud Vault lê os segredos na partida como mais uma fonte de configuração, e os _placeholders_ do `application.yml` continuam os mesmos, como aconteceu com o `configtree:`. O passo mais valioso é a credencial de banco **temporária**: o cofre cria um usuário do PostgreSQL com validade de horas para cada instância, e a senha do banco deixa de ser um segredo permanente (e a Pergunta 3 deixa de existir). O preço é a dependência: sem o cofre, nenhuma instância sobe.
- **Rotação do segredo dos _tokens_ sem _logout_ geral.** O desenho com duas chaves válidas e o identificador `kid` está nos Próximos Passos do Capítulo 9. Com segredos em arquivo, ele vira dois arquivos (`RESERVAS_JWT_SEGREDO_ATUAL` e `RESERVAS_JWT_SEGREDO_ANTERIOR`): o emissor assina com a atual, o leitor aceita as duas, e a anterior sai depois de duas horas, a validade do _token_. É também o que permite a troca réplica a réplica da Pergunta 4.
- **Recalcular o _hash_ quando o custo do BCrypt subir.** Se uma medição futura no _hardware_ de produção justificar o custo 11 ou 12 (Seção 14.1), os _hashes_ existentes continuam com custo 10 até o próximo _login_ de cada pessoa. O Spring Security faz a troca sozinho: o `BCryptPasswordEncoder` com o custo novo responde `true` em `upgradeEncoding` para um _hash_ mais fraco, e o `DaoAuthenticationProvider`, com um `UserDetailsPasswordService` registrado (`setUserDetailsPasswordService`), grava o _hash_ recalculado logo depois de uma autenticação bem-sucedida, a única ocasião em que a senha em texto está disponível. Ninguém precisa trocar a senha, e a migração termina sozinha para quem usa o sistema. A mesma peça serve à migração para o Argon2id, nos Próximos Passos do Capítulo 9.
- **Segredos fora do _heap dump_.** Nenhuma técnica tira um segredo da memória do processo que o usa, mas é possível reduzir o tempo em que ele existe em texto: a senha do banco só é necessária ao abrir conexões, e um `DataSource` que lê o arquivo a cada conexão nova, em vez de guardar a `String`, deixa no _heap_ só o que o _driver_ guarda. O ganho é pequeno diante do risco de complicar a configuração; a disciplina sobre os _heap dumps_ (Pergunta 1) continua sendo a defesa principal.

#### Orquestração e Borda

- **Kubernetes: as sondas separadas.** As duas rotas do capítulo foram feitas para um orquestrador. Num `Deployment`, cada uma vira uma sonda, com uma terceira para a partida:

  ```yaml
  livenessProbe:
    httpGet: { path: /actuator/health/liveness, port: 8081 }
    periodSeconds: 10
    failureThreshold: 3
  readinessProbe:
    httpGet: { path: /actuator/health/readiness, port: 8081 }
    periodSeconds: 5
    failureThreshold: 3
  startupProbe:
    httpGet: { path: /actuator/health/liveness, port: 8081 }
    periodSeconds: 2
    failureThreshold: 30      # até 60 s para a partida
  ```

  A sonda de partida suspende as outras duas até a primeira resposta positiva, e protege a JVM que ainda está carregando o contexto (8,1 segundos na Seção 14.3) de ser reiniciada pela _liveness_. A _readiness_ tira a réplica do `Service` quando o banco cai, sem reiniciá-la (Pergunta 2). O segredo vira um `Secret` montado como volume em `/run/secrets`, e o `configtree:` continua lendo o mesmo diretório; o limite de memória vai para `resources.limits.memory`, e a conta de 45% da Seção 14.2 continua valendo.
- **Kustomize ou Helm no lugar das sobreposições.** A base e as sobreposições do Compose têm equivalentes diretos: o Kustomize aplica _patches_ por ambiente sobre uma base de manifestos, sem linguagem de modelos; o Helm gera os manifestos de um modelo com valores por ambiente, e empacota a aplicação para outras equipes. Para um único sistema, o Kustomize é a tradução mais próxima do que o capítulo fez.
- **Autenticação HTTP Basic na porta de gestão.** Quando a porta 8081 precisar atravessar redes que não são só da aplicação (um Prometheus central da empresa), a cadeia `gestao` passa a exigir um usuário próprio para o coletor de métricas, mantendo as sondas livres para o _healthcheck_ local:

  ```java
  .authorizeHttpRequests(r -> r
          .requestMatchers(EndpointRequest.to("health")).permitAll()
          .requestMatchers(EndpointRequest.to("prometheus"))
                  .hasRole("METRICAS")
          .anyRequest().denyAll())
  .httpBasic(Customizer.withDefaults())
  ```

  O usuário vem de um `UserDetailsService` próprio da cadeia de gestão, com a senha num segredo em arquivo; o Prometheus a envia com `basic_auth` na configuração de coleta. É mais um segredo para criar, montar e rodar, o preço que a Seção 14.3 evitou.
- **`503` com `Retry-After` para o _pool_ esgotado.** O capítulo manteve o `500` quando nenhuma conexão chega em 3 segundos. A alternativa traduz a `SQLTransientConnectionException` do Hikari, achada na cadeia de causas da `CannotCreateTransactionException`, para `503 servico-indisponivel` com `Retry-After: 2`, o mesmo tipo que a borda já usa. O ganho é um cliente que sabe esperar; o custo é o tipo `503` passar a ter dois significados (API fora e API saturada) e o `requestId` continuar sendo o único caminho para distinguir os dois. Vale quando houver clientes automáticos que respeitam o `Retry-After`.
- **`real_ip` com o balanceador real.** As três linhas da Seção 14.6 usam uma faixa ilustrativa. No servidor real, a faixa é a do balanceador, e a verificação é medir: com o limite de taxa ligado, duas máquinas diferentes da rede da empresa, atrás do balanceador, devem ter baldes separados (uma esgota o seu, e a outra ainda consegue o _login_). Se o balanceador falar o protocolo PROXY em vez de escrever o `X-Forwarded-For`, o nginx usa `listen ... proxy_protocol` e `real_ip_header proxy_protocol`.
- **Limite de taxa distribuído com Bucket4j e Redis.** Com várias instâncias do nginx, ou com o limite dentro da aplicação, um balde compartilhado no Redis dá um limite exato entre instâncias. O Bucket4j implementa o balde de fichas sobre o Redis, num filtro de _servlet_ antes do Spring Security; a chave pode combinar endereço e conta, e permite os atrasos progressivos por conta que os Próximos Passos do Capítulo 9 preferem a um bloqueio duro. O preço é um serviço a mais no caminho de toda autenticação, e uma decisão sobre o que fazer quando o Redis estiver fora (deixar passar ou recusar tudo).

#### Recuperação e Vulnerabilidades

- **_Backup_ físico com arquivamento contínuo do WAL.** O `pg_dump` diário aceita perder até um dia. O PostgreSQL grava cada mudança no WAL antes de aplicá-la; arquivando esses segmentos continuamente (`archive_mode = on`, com o pgBackRest ou o WAL-G enviando-os para um armazenamento externo) e mantendo uma cópia física de base (`pg_basebackup`), o banco pode ser restaurado até qualquer instante (_point-in-time recovery_), com RPO de minutos. O ensaio continua obrigatório: restaurar para um instante escolhido, num banco descartável, e conferir a V5, como na Seção 14.6.
- **Trivy na integração contínua, com exceções datadas e SBOM.** A varredura da Seção 14.6 foi manual. Na integração contínua, ela roda a cada imagem construída e barra achados críticos novos (`--exit-code 1 --severity CRITICAL`), com um arquivo `.trivyignore` para os achados triados, cada um com o motivo e uma data de expiração, para que a exceção volte a ser decidida:

  ```text
  # .trivyignore: triagem de 04/12/2026, revisar até 04/03/2027
  # spring-webmvc 6.2.19: a API não usa XsltView nem SSE (Cap. 14)
  CVE-2026-47884 exp:2027-03-04
  CVE-2026-47890 exp:2027-03-04
  ```

  A mesma etapa gera a lista de componentes da imagem, a SBOM (`trivy image --format cyclonedx`), guardada com cada versão publicada; quando um CVE novo aparecer, a pergunta "alguma versão em produção tem essa biblioteca?" é respondida pela SBOM, sem reconstruir nada. Uma varredura agendada das imagens já publicadas cobre os CVEs que aparecem sem nenhuma mudança no projeto.
- **Migração para o Spring Boot 4.** É o plano que o ADR-012 registrou, e o que remove as duas vulnerabilidades aceitas. É uma mudança de versão maior: Spring Framework 7, Jakarta EE 11, Jackson 3 (com outro pacote e outro modelo de configuração, o que atinge o `JacksonConfig` e o _mixin_ do `ProblemDetail`), Spring Security 7 e Hibernate 7, além do Springdoc compatível. A suíte de 134 testes, com o instantâneo do contrato, é o que torna a migração verificável: o contrato publicado não pode mudar, e o instantâneo prova que não mudou. As três versões sobrescritas no `pom.xml` saem na mesma mudança.
- **`apk upgrade` na imagem.** Enquanto a imagem de base não é republicada, as correções do Alpine podem ser aplicadas no estágio final do `Dockerfile` (`RUN apk upgrade --no-cache`), antes de criar o usuário. O preço é a reprodutibilidade: a mesma linha produz imagens diferentes em dias diferentes, o oposto da fixação por _digest_ dos Próximos Passos do Capítulo 13. Um meio-termo é usar a linha só numa construção de emergência, com uma etiqueta própria, e voltar à base oficial quando ela for republicada. Não foi medido no livro, porque o ambiente de validação não alcança os repositórios do Alpine.

#### _Logs_

- **Rotação dos _logs_ do Docker e retenção pela LGPD.** O _driver_ padrão do Docker, `json-file`, guarda a saída de cada contêiner sem limite de tamanho. Na sobreposição de produção, um bloco comum limita o espaço e define o prazo de fato:

  ```yaml
  x-logs: &logs
    logging:
      driver: json-file
      options:
        max-size: "20m"
        max-file: "5"
  ```

  Cada serviço recebe `<<: *logs`. Com 5 arquivos de 20 MB, o que passa disso é apagado, e o prazo de retenção do endereço IP no _log_ do nginx deixa de ser "para sempre". O prazo real, em dias, depende do volume; se a finalidade exigir guardar mais (investigação de abuso), os _logs_ vão para um coletor central (Loki, Elasticsearch) com retenção configurada por índice, e a política fica escrita, com a finalidade de cada campo.
- **Silenciar a duplicata do Tomcat.** A linha sem `requestId` da Seção 14.4 vem do _logger_ de 83 caracteres que o Tomcat usa para o `dispatcherServlet`. O nome tem pontos e colchetes, e a chave do Spring Boot precisa da forma entre colchetes, `"[...]"`, para que os pontos não sejam lidos como níveis da propriedade. Para caber em 80 colunas, a chave usa a forma explícita do YAML (`?` para a chave, `:` para o valor) e uma barra invertida no fim da linha, que junta as duas partes do texto sem espaço:

  ```yaml
  logging:
    level:
      ? "[org.apache.catalina.core.ContainerBase.[Tomcat].[localhost]\
        .[/].[dispatcherServlet]]"
      : off
  ```

  Medido para este gabarito, com o arquivo acima somado à configuração (`SPRING_CONFIG_ADDITIONAL_LOCATION`) e três requisições autenticadas com o banco parado: sem ele, cada falha no filtro deixou o evento do `ErroForaDoMvcController` e uma linha do _logger_ do Tomcat; com ele, 3 falhas, 3 eventos com o identificador e nenhuma linha do Tomcat. O custo é perder o registro do Tomcat de qualquer exceção que chegue até ele. Como o controlador do Capítulo 11 registra toda falha que trata, com o identificador, a duplicata pode sair; vale repetir o ensaio da trava segurada da Seção 14.4 para conferir que nenhum `500` ficou sem evento.
- **Quando forçar outro coletor de lixo.** A JVM escolheu o Serial GC por causa do limite de 512 MB (Seção 14.2), e a maior pausa medida foi de 0,18 segundo. Forçar o G1 (`-XX:+UseG1GC`) vale quando as pausas aparecerem na latência: a série `jvm_gc_pause_seconds_max` acima de algumas centenas de milissegundos coincidindo com o p99 alto. O G1 pausa menos, ao custo de mais memória fora do _heap_ (as estruturas do próprio coletor), e a conta dos 45% precisa ser refeita com o NMT. Com um limite maior e mais núcleos, a JVM escolheria o G1 sozinha; com _heaps_ de vários _gigabytes_ e exigência de pausas de poucos milissegundos, o ZGC (`-XX:+UseZGC`) é a opção seguinte. Nenhuma troca de coletor se justifica sem a métrica que a peça.
