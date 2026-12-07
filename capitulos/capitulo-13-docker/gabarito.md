# Gabarito do Capítulo 13 — Empacotando e Orquestrando com Docker e Docker Compose

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

As respostas usam o modelo de camadas da Seção 13.1, o `Dockerfile` da Seção 13.2, o contexto da Seção 13.3, os segredos da Seção 13.5 e o _proxy_ da Seção 13.6. Os números foram medidos no projeto real, com o Docker Engine 29.9.3, o Docker Compose 5.7.1 e as imagens do capítulo. Duas respostas trazem medições feitas para este gabarito, fora do capítulo: a reconstrução com um único `COPY . .` (Pergunta 1) e o segredo gravado por `ARG` e `ENV` (Pergunta 2). Os tempos variam de máquina para máquina; o que importa são as proporções.

### Pergunta 1 — O _cache_ que não funciona

A pergunta parece de estilo, e é sobre o que cada camada guarda e quando ela é refeita. A lição: **a ordem das instruções e o contexto decidem, juntos, o tempo de cada reconstrução e o que viaja com ela**.

**a) O tempo de reconstrução.**

Com um único `COPY . .` antes do `go-offline`, a camada que resolve as dependências passa a depender de todos os arquivos do contexto. Qualquer mudança em qualquer arquivo a invalida, e com ela tudo o que vem depois. Medido no projeto, com a montagem de _cache_ do Maven já aquecida:

| Mudança | `Dockerfile` do livro | Com `COPY . .` e sem `.dockerignore` |
| :--- | :--- | :--- |
| Uma classe em `src/` | 7,7 s (só o `package`) | 12,3 s (`go-offline` 3,7 s + `package` 7,3 s) |
| O `README.md` | nada a refazer | 11,7 s (tudo de novo) |

A diferença de 4,6 segundos por reconstrução parece pequena porque a montagem de _cache_ esconde o problema: o `go-offline` refeito não baixa nada, só confere o repositório local. Em uma máquina nova, ou em um servidor de integração contínua sem o _cache_ da montagem, a mesma mudança de uma classe pagaria de novo os 68 segundos de _download_ medidos na construção fria. E a segunda linha é a mais reveladora: uma mudança em um arquivo que a aplicação nem usa reconstrói a imagem inteira. Com a lista de permissão do livro, o `README.md` nem chega ao construtor, e a reconstrução sai toda do _cache_.

**b) O que entra no contexto e na imagem.**

Sem o `.dockerignore`, o contexto volta aos 63,27 MB da Seção 13.3: o `target/` (61 MB), o `.git/`, o `.env` e a chave privada do TLS em `proxy/certificados/`. Com o `COPY . .`, tudo isso entra no estágio de compilação. Medido no estágio, construído à parte com `--target compilacao`:

```text
$ docker run --rm --entrypoint ls reservas:compilacao-q1 -a /build
. .. .env .env.exemplo .git .gitignore Dockerfile README.md
compose.proxy.yaml compose.yaml extraido pom.xml proxy src target
```

A imagem final, por outro lado, continua igual: o segundo estágio copia só os diretórios extraídos (`/app` com `lib/` e o JAR), e a listagem da imagem medida mostrou exatamente isso. Os dois estágios seguraram o estrago, mas não o eliminaram, por três motivos:

1. **O estágio de compilação fica no _cache_ de quem constrói**, com o `.env` e a chave dentro de uma camada. Basta um `docker build --target compilacao` para transformá-lo em imagem, e um _cache_ exportado para um registro na integração contínua (Próximos Passos) leva essas camadas junto.
2. **O `target/` da máquina entra na compilação.** O Maven compara datas de arquivos para decidir o que recompilar, e classes ou recursos que só existiam na máquina de quem construiu podem acabar no JAR. A imagem deixa de ser função apenas do código versionado.
3. **A defesa passa a depender de uma única linha.** O desenho do livro tinha duas barreiras independentes (contexto e estágios); com a mudança, sobra uma.

**c) O estágio único.**

Juntando os estágios, o `COPY . .` passa a ser feito na própria imagem final, no diretório de trabalho `/app`. É a Caixa de Destaque "O `.env` que a imagem leria", da Seção 13.3: o `application.yml` importa `optional:file:.env[.properties]`, um caminho **relativo ao diretório de trabalho** do processo, e o diretório de trabalho é exatamente onde o `.env` foi copiado. A aplicação o lê na partida. Medido: com só o `DB_URL` passado na execução, a imagem subiu (`Started ReservasApplication in 6.948 seconds`), autenticando no banco com a senha do `.env` copiado e assinando _tokens_ com o segredo dele. A imagem "funciona", e quem a baixar de um registro leva as credenciais de quem a construiu. O colega simplificou o `Dockerfile` e publicou os segredos da própria máquina.

### Pergunta 2 — O segredo no `ARG`

A pergunta é sobre o que uma imagem lembra. A lição: **o que passa por uma instrução de construção vira parte da imagem, e um segredo publicado não se despublica**.

**a) Onde o valor aparece.**

Medido com uma imagem derivada da `reservas:1.0`, construída com `--build-arg DB_SENHA=senha-do-build-123`:

```text
$ docker history --no-trunc reservas:arg --format '{{.CreatedBy}}'
ENV DB_SENHA=senha-do-build-123
ARG DB_SENHA=senha-do-build-123
...

$ docker image inspect reservas:arg \
    --format '{{range .Config.Env}}{{println .}}{{end}}' | grep DB_
DB_SENHA=senha-do-build-123
```

O valor está em três lugares: no histórico da imagem, nos dois registros, e nos metadados de ambiente, que todo contêiner criado a partir dela herda (e que o `docker inspect` de cada contêiner mostra). O `ENV` torna o valor parte permanente da configuração da imagem; mesmo sem ele, um `ARG` usado em um `RUN` fica registrado no histórico da camada que o usou.

Um detalhe da medição merece destaque. O BuildKit tem uma verificação, `SecretsUsedInArgOrEnv`, que avisa quando um `ARG` ou um `ENV` parece guardar um segredo. Construída com o nome `DB_PASSWORD`, a mesma imagem produziu dois avisos (`Do not use ARG or ENV instructions for sensitive data (ARG "DB_PASSWORD")`); com o nome `DB_SENHA`, nenhum. A verificação procura palavras em inglês no nome da variável. É uma rede de proteção útil, e não uma garantia, sobretudo em um projeto que nomeia as coisas em português.

**b) O registro e a linha apagada.**

Quando a imagem vai para um registro, o segredo vai junto, para todos que podem baixá-la: outros times, servidores de integração contínua, máquinas de quem testou uma versão antiga. Cada uma guarda a imagem no próprio _cache_, e o registro guarda cada versão pelo seu _digest_ (o _hash_ do conteúdo), mesmo quando a etiqueta passa a apontar para outra.

Apagar a linha do `Dockerfile` e reconstruir produz uma imagem **nova** e limpa; a antiga continua existindo, inteira, em todos esses lugares. Não há como recolher cópias. A resposta a um vazamento é tratar o segredo como perdido: trocar a senha no banco (`ALTER USER reservas PASSWORD ...` pelo `psql`, Seção 13.5), atualizar o `.env` de cada ambiente, e só então limpar as versões antigas do registro, sabendo que a limpeza reduz a exposição futura, mas não desfaz a passada. É o mesmo raciocínio da chave dos _tokens_ do Capítulo 9: um segredo vazado se troca, não se esconde.

**c) O caminho do capítulo, e o seu limite.**

O segredo não entra na construção: a imagem é a mesma para todos os ambientes, e o valor chega na **execução**, pelo ambiente do contêiner, a partir do `.env` de cada máquina (`${DB_SENHA:?defina no .env}`, com falha rápida). A prova de que a imagem está limpa é a varredura com controle positivo da Seção 13.5.

O limite é o que o capítulo mediu: variáveis de ambiente aparecem no `docker inspect` e no ambiente de qualquer processo do contêiner. O passo seguinte, no Capítulo 14, são os `secrets` do Compose, montados como arquivos em `/run/secrets/` e lidos pelo Spring com `configtree:`. E, se um dia a **construção** precisar de um segredo (credenciais de um repositório Maven privado, por exemplo), o BuildKit tem uma montagem própria para isso, `RUN --mount=type=secret,id=maven ...`, que entrega o arquivo só durante aquele `RUN`, sem gravá-lo em nenhuma camada nem no histórico.

### Pergunta 3 — O `Location` do balanceador

A pergunta é sobre confiança. A lição: **aceitar cabeçalhos `X-Forwarded-*` é aceitar que alguém diga à aplicação qual é o endereço dela, e isso só é seguro onde a topologia garante quem pode dizer**.

**a) O diagnóstico.**

O `Location` é montado por `ServletUriComponentsBuilder.fromCurrentRequest()`, a partir da requisição que a aplicação recebeu. O balanceador termina o TLS e abre uma conexão nova, em HTTP, com o endereço interno da instância (`10.0.3.17:8080`) no cabeçalho `Host`. A aplicação, com a estratégia padrão (`none`), ignora qualquer cabeçalho `X-Forwarded-*` e monta o endereço com o esquema, o _host_ e a porta que vê. É o resultado da segunda linha da tabela da Seção 13.6, com outro endereço interno. O mesmo erro aparece no `servers` do documento OpenAPI, que o Springdoc monta da mesma forma.

Faltam duas coisas, e as duas são necessárias: o balanceador precisa **enviar** os quatro cabeçalhos (`Proto`, `Host`, `Port` e `For`), e a aplicação precisa **lê-los** (`server.forward-headers-strategy`). Muitos balanceadores gerenciados enviam `X-Forwarded-Proto` e `X-Forwarded-For` por padrão, mas não o `Host` nem a `Port`; vale conferir na documentação do produto, e conferir na prática com um `POST` e o `Location` da resposta.

**b) Por que o `native` aceitou o cabeçalho forjado.**

A `RemoteIpValve` do Tomcat só aceita os cabeçalhos de conexões vindas de endereços da lista `internal-proxies`, e a lista padrão inclui todas as faixas privadas: `10.0.0.0/8`, `172.16.0.0/12` e `192.168.0.0/16`. A instância tem um endereço da faixa `10.0.0.0/8` e, pelo resultado do teste, a porta 8080 dela é alcançável de dentro da rede corporativa. A máquina de quem testou também tem um endereço privado, provavelmente da mesma faixa. Para a válvula, uma requisição direta dessa máquina vem de um "_proxy_ de confiança", e um `X-Forwarded-Host: atacante.example` vira `Location: https://atacante.example/...`. É a medição da Seção 13.6, com a rede corporativa no lugar da _gateway_ do Docker. A consequência vai além do `Location`: o `servers` do documento OpenAPI e o endereço do cliente registrado nos _logs_ (`X-Forwarded-For`) também passam a ser escolhidos por quem faz a requisição.

**c) As duas correções.**

Na **configuração**, restringir os _proxies_ de confiança aos endereços do balanceador, com uma expressão regular:

```yaml
server:
  forward-headers-strategy: native
  tomcat:
    remoteip:
      # só os endereços do balanceador (expressão regular)
      internal-proxies: 10\.0\.1\.(10|11)
```

Exige que os endereços do balanceador sejam conhecidos e estáveis. Balanceadores gerenciados costumam ter endereços que mudam, dentro de uma sub-rede própria; nesse caso, a expressão cobre a sub-rede do balanceador, e não a rede inteira.

Na **topologia**, garantir que só o balanceador alcance a porta 8080 das instâncias (regras de rede ou grupos de segurança da plataforma), e que o balanceador **defina** os quatro cabeçalhos, substituindo os que o cliente mandar. É o desenho da Seção 13.6, em que a API não tem porta publicada e só o _proxy_ está na mesma rede que ela. Exige controle sobre a rede da plataforma, e tem a vantagem de proteger também tudo o que não é HTTP.

As duas se somam, como as camadas de defesa do Capítulo 11: a topologia impede que um cliente chegue à aplicação sem passar pelo balanceador; a configuração garante que, se alguém chegar, os cabeçalhos dele não sejam aceitos.

### Pergunta 4 — O _deploy_ de 10 segundos

A pergunta é sobre quem recebe o sinal. A lição: **o desligamento gracioso só acontece se o sinal chegar à JVM, e o sinal só chega a quem é o PID 1**.

**a) O tempo e o código de saída.**

Com o _script_ como `ENTRYPOINT`, o PID 1 do contêiner é o `/bin/sh` que executa o _script_, e a JVM é um processo filho dele. O `docker stop` envia o `SIGTERM` ao PID 1. O `sh` não repassa o sinal ao filho, e o PID 1 de um _namespace_ ignora os sinais para os quais não instalou tratamento: nada acontece. O Docker espera os 10 segundos do prazo e envia o `SIGKILL`, que o _kernel_ executa sobre todos os processos do contêiner. O código de saída 137 é 128 + 9, morte pelo sinal 9. É a terceira linha da tabela medida na Seção 13.2: 10,15 s e 137, sem nenhuma linha de desligamento no _log_.

**b) A reserva de Marina.**

Com o `SIGKILL`, a JVM some no meio do `POST /reservas`. A conexão TCP de Marina é encerrada pelo _kernel_ sem resposta HTTP: o cliente recebe um erro de conexão, e não um `201` nem um `409`. O que fica no banco depende de onde a requisição estava:

- **Antes do _commit_:** o PostgreSQL percebe a conexão encerrada e desfaz a transação. Nenhuma reserva foi gravada, a trava da sala é liberada, e o banco continua íntegro.
- **Depois do _commit_ e antes da resposta:** a reserva existe, e Marina não sabe. Se ela tentar de novo, a RN07 encontra a reserva que ela mesma criou e responde `409 conflito-de-horario`: o sistema está certo, e a experiência é a de um sistema errado.

A RNF01 continua valendo: a atomicidade da transação garante que não existe reserva pela metade, e as travas e a V5 continuam impedindo o _double booking_. O que se perde é a certeza do cliente sobre o resultado, e é por isso que a forma _exec_ importa. Com o `SIGTERM` entregue à JVM, o desligamento gracioso espera a requisição de Marina terminar (até 30 segundos, pelo padrão do Spring Boot), e ela recebe o `201` antes de o processo sair. Tornar a criação segura para repetir, com uma chave de idempotência enviada pelo cliente, é uma evolução de contrato que o livro não adota.

**c) A correção e a verificação.**

A correção é uma palavra: a última linha do _script_ passa a ser `exec java -jar reservas-0.0.1-SNAPSHOT.jar`. O `exec` substitui o processo do _shell_ pelo da JVM, que herda o PID 1. Para o caso do enunciado, calcular uma opção da JVM, há uma alternativa que dispensa o _script_: a variável `JAVA_TOOL_OPTIONS` (Seção 13.2), definida no `compose.yaml` ou no `Dockerfile`, com o `ENTRYPOINT` na forma _exec_.

A verificação usa três medições do capítulo:

```text
$ docker compose logs api | grep -o 'with PID [0-9]*'
with PID 1

$ time docker compose stop api
real    0m0.42s

$ docker inspect reservas-api-1 --format '{{.State.ExitCode}}'
143
```

A primeira confirma que a JVM é o PID 1 (a linha de partida do Spring Boot o informa); a segunda, que a parada leva menos de um segundo, e não dez; a terceira, que o processo saiu pelo `SIGTERM`, depois de tratá-lo. O _log_ da parada deve mostrar `Graceful shutdown complete` e `HikariPool-1 - Shutdown completed.`.

### Próximos Passos de Evolução

- **Cloud Native Buildpacks e Jib.** As duas alternativas da Seção 13.2 produzem a imagem sem `Dockerfile`. Os Buildpacks, acionados por `mvn spring-boot:build-image`, usam um construtor (por padrão, o do projeto Paketo) que detecta a aplicação Java, escolhe o JRE, separa as camadas do Spring Boot, roda o processo com um usuário não-root e ajusta a memória da JVM ao limite do contêiner com uma calculadora própria. O Jib, um _plugin_ do Maven (`jib-maven-plugin`), monta a imagem a partir das classes e das dependências do projeto, também em camadas, e a envia direto a um registro (`mvn compile jib:build`), sem Docker na máquina que constrói. Os dois tomam, por convenção, boas decisões que este capítulo tomou à mão; a troca é visibilidade por manutenção. Valem quando muitos serviços precisam de imagens padronizadas, e o `Dockerfile` explícito passa a ser uma cópia a mais para manter.
- **Imagens _distroless_ e JRE sob medida com `jlink`.** As imagens _distroless_ (como `gcr.io/distroless/java21-debian12`, com a variante `:nonroot`) trazem só a JVM e o mínimo para ela rodar: sem _shell_, sem gerenciador de pacotes, com menos pacotes para ter vulnerabilidades. O preço é a investigação: sem `sh`, `ip` ou `wget`, os comandos das Seções 13.4 e 13.7 não funcionam dentro do contêiner, e a depuração passa a usar contêineres auxiliares. O `jlink`, do próprio JDK, monta um JRE só com os módulos da plataforma que a aplicação usa, listados pelo `jdeps`; em um estágio a mais do `Dockerfile`:

  ```dockerfile
  RUN jdeps --ignore-missing-deps --print-module-deps \
        --multi-release 21 --class-path 'extraido/dependencies/lib/*' \
        extraido/application/reservas-0.0.1-SNAPSHOT.jar > modulos.txt \
   && jlink --add-modules "$(cat modulos.txt)" --strip-debug \
        --no-man-pages --no-header-files --output /jre
  ```

  O JRE resultante vai para uma imagem de base mínima com `COPY --from`. O risco é um módulo que só é usado por reflexão e que o `jdeps` não enxerga: a falha aparece na execução, e a suíte precisa rodar contra a imagem final.
- **Partida acelerada com CDS e o _cache_ AOT.** A JVM pode gravar, em uma execução de treino, o resultado do carregamento e da verificação das classes (o _Class Data Sharing_, CDS) e reaproveitá-lo nas partidas seguintes. O Spring Boot 3.3 em diante facilita o treino: a aplicação sobe com `-Dspring.context.exit=onRefresh` e `-XX:ArchiveClassesAtExit=app.jsa`, sai assim que o contexto fica pronto, e as execuções seguintes usam `-XX:SharedArchiveFile=app.jsa`. É por isso que a forma extraída das camadas importa: o arquivo de CDS depende do caminho exato dos JARs. Nas versões mais novas do Java (24 em diante), o _cache_ AOT do Projeto Leyden estende a ideia às classes já ligadas e aos perfis de execução. O treino vira um passo da construção da imagem, e o ganho precisa ser medido no projeto, com a partida de 6,5 s do capítulo como referência; ele importa mais em plataformas que sobem instâncias sob demanda do que em um sistema que sobe uma vez por _deploy_.
- **_Cache_ do BuildKit exportado na integração contínua.** A montagem de _cache_ do Maven e o _cache_ de camadas vivem no BuildKit da máquina que constrói; um executor de integração contínua que começa vazio a cada execução paga a construção fria (1 min 20 s) toda vez. O BuildKit exporta e importa o _cache_ de camadas:

  ```bash
  docker buildx build \
    --cache-from type=registry,ref=registro.example/reservas:cache \
    --cache-to type=registry,ref=registro.example/reservas:cache,mode=max \
    -t registro.example/reservas:1.0 --push .
  ```

  Com `mode=max`, também as camadas do estágio de compilação vão para o registro: é mais um motivo para o `.dockerignore` em lista de permissão (Pergunta 1). As montagens de _cache_ (`--mount=type=cache`) não entram nesse _cache_ exportado; para elas, os serviços de integração contínua oferecem armazenamento próprio entre execuções, ou a camada do `go-offline` passa a carregar o peso sozinha.
- **Imagens fixadas por _digest_.** As etiquetas do capítulo (`eclipse-temurin:21-jre-alpine`, `postgres:16-alpine`) são móveis: apontam hoje para uma imagem e amanhã para outra, com correções de segurança. Foi assim que o JDK do construtor (21.0.12.1) e o JRE da execução (21.0.13.1) saíram de datas diferentes. Para uma construção reproduzível, a imagem de base é fixada pelo _digest_:

  ```dockerfile
  FROM eclipse-temurin:21-jre-alpine@sha256:<digest da imagem testada>
  ```

  O _digest_ identifica um conteúdo exato e não muda. O preço é que as correções de segurança deixam de chegar sozinhas: a atualização do _digest_ passa a ser uma mudança no repositório, proposta por uma ferramenta como o Dependabot ou o Renovate, revisada e testada como qualquer outra. É a troca entre reprodutibilidade e atualização automática, decidida a favor da primeira e compensada por automação.
- **Varredura de vulnerabilidades e SBOM.** A imagem de 133 MB tem os pacotes do Alpine, o JRE e 79 JARs, e qualquer um deles pode ter uma vulnerabilidade publicada depois da construção. Ferramentas como Trivy, Grype ou Docker Scout comparam o conteúdo da imagem com as bases de vulnerabilidades conhecidas (`trivy image reservas:1.0`, `docker scout cves reservas:1.0`) e podem barrar uma imagem na integração contínua acima de um nível de gravidade. O BuildKit também gera uma lista de materiais da imagem, a SBOM (`docker buildx build --sbom=true`), que permite responder, meses depois, se alguma versão publicada contém a biblioteca do alerta do dia. A varredura não substitui a imagem mínima: cada pacote a menos é uma vulnerabilidade a menos para analisar. O Capítulo 14 trata do que acontece depois, quando um alerta chega com a aplicação em produção.
