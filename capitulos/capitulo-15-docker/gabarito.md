# Gabarito do Capítulo 15 — Empacotamento e Execução com Docker e Docker Compose

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

### Pergunta 1 — O *cache* que não funciona

**a) Qualquer arquivo passa a refazer a compilação inteira.**

Com `COPY . .` no lugar dos dois `COPY`, a primeira instrução do estágio passa a depender de **todos** os arquivos do contexto. Mudar uma classe invalida a cópia e, com ela, a resolução de dependências, que antes ficava em *cache*. Mudar o `README` tem o mesmo efeito, por um arquivo que a aplicação nem lê.

Medido na mesma máquina, com o *cache* do Maven já aquecido:

| Mudança | `Dockerfile` do livro | Com `COPY . .`, sem `.dockerignore` |
| :--- | :--- | :--- |
| Uma classe | 6,2 s | 9,0 s |
| O `README` | 0,6 s (nada é refeito) | 8,6 s |
| Nenhuma | 0,6 s | 0,6 s |

A diferença na mudança de classe é pequena porque a montagem `--mount=type=cache` guarda o repositório do Maven fora das camadas, e as dependências não são baixadas de novo; o Maven só volta a resolvê-las. O estrago está na segunda linha: cada mudança de documentação, de configuração do editor ou de um arquivo do Compose passa a custar uma compilação. Em uma máquina sem aquele *cache*, como um servidor de integração contínua novo, cada uma delas voltaria a baixar as dependências.

**b) Todo o diretório.**

Sem o `.dockerignore`, o contexto leva o `.env`, o `.git/` com todo o histórico, o `target/` com o JAR de 65 MB da última compilação local, a chave privada do *proxy* em `proxy/` e qualquer arquivo que esteja na raiz. Na medição da Seção 15.4, foram 66,8 MB, contra 267 kB.

**c) O mesmo de antes.**

O estágio final só copia, com `COPY --from`, os quatro diretórios extraídos do JAR. O `.env` e o `.git/` param no estágio de compilação, que é descartado. Das duas defesas independentes da Seção 15.4, sobrou uma, e ela segura. Mas o estágio de compilação continua guardado no *cache* do construtor com os segredos dentro, e uma mudança futura no `Dockerfile` pode fazer a sobra virar perda.

**d) O `.env` de quem construiu, porque a aplicação o importa do diretório de trabalho.**

O `application.yml` traz `optional:file:.env[.properties]` em `spring.config.import`, um caminho relativo ao diretório de onde a aplicação é executada. Com um estágio só, o `COPY . .` põe o `.env` em `/app`, que é o `WORKDIR`. A aplicação lê as credenciais de quem construiu a imagem e sobe sem que ninguém as informe, como a Seção 15.4 mediu (`Started ReservasApplication`, só com o `DB_URL`). Quem baixar a imagem de um registro leva junto a senha do banco e o segredo dos *tokens*.

### Pergunta 2 — O segredo no `ARG`

**a) Na própria imagem, em três lugares, e fora dela.**

Medido com um `Dockerfile` de três linhas e `--build-arg DB_SENHA=valor-secreto-123`:

```text
$ docker history --no-trunc argtest --format '{{.CreatedBy}}' | head -2
ENV DB_SENHA=valor-secreto-123
ARG DB_SENHA=valor-secreto-123

$ docker inspect argtest --format '{{range .Config.Env}}{{println .}}{{end}}'
DB_SENHA=valor-secreto-123
```

O valor está no histórico das instruções, na configuração da imagem e, por consequência, no ambiente de todo contêiner criado a partir dela. A configuração não é comprimida: a busca no arquivo do `docker save`, que a Seção 15.6 fez dar zero para a imagem do livro, encontra o valor em texto puro. Fora da imagem, ele fica no histórico do terminal de quem construiu e nos *logs* da integração contínua, se a construção for feita lá.

**b) Ele passa a ser de todos que podem baixar a imagem.**

Qualquer pessoa ou sistema com acesso de leitura ao registro lê a senha com um `docker inspect`, sem executar nada. E a imagem se espalha: espelhos, *caches* de servidores, máquinas de quem a baixou. Um registro público torna a senha pública.

**c) Não.**

A imagem publicada é imutável e identificada pelo seu resumo criptográfico (*digest*). Reconstruir gera **outra** imagem; a antiga continua no registro, nas *tags* que apontavam para ela e em todas as cópias já baixadas. O segredo deve ser considerado vazado: a senha do banco precisa ser **trocada** (na ordem certa, Pergunta 3 do Capítulo 16), e as imagens antigas, apagadas do registro, sabendo que isso não alcança as cópias.

**d) O segredo chega na execução, e não na construção.**

O `compose.yaml` contém só referências, como `${DB_SENHA:?...}`, resolvidas na subida a partir do `.env` ou do *shell*, e entregues ao ambiente do contêiner. A imagem não carrega nenhum segredo, o que a busca com controle positivo da Seção 15.6 comprova. O limite: o ambiente do contêiner aparece no `docker inspect`, para quem tem acesso ao Docker da máquina. O Capítulo 16 troca as variáveis por arquivos montados em `/run/secrets`, que o `docker inspect` não mostra.

### Pergunta 3 — O `Location` do balanceador

**a) A requisição que recebeu, sem os cabeçalhos do balanceador.**

O controller monta o `Location` com `ServletUriComponentsBuilder.fromCurrentRequest()`, a partir do esquema, do *host* e da porta da requisição que chegou à API. Essa requisição é a interna: HTTP, para `10.0.3.17:8080`. O balanceador provavelmente envia os cabeçalhos `X-Forwarded-*` com o endereço público, mas a estratégia padrão, `none`, os ignora. Falta a aplicação ler esses cabeçalhos, e só de quem tem o direito de enviá-los.

**b) Porque `native` confia em qualquer endereço privado.**

Com `native`, o Tomcat aceita os `X-Forwarded-*` de conexões que vêm de endereços internos, e o padrão inclui todas as faixas privadas, como `10.0.0.0/8`. A máquina de quem fez o teste de invasão também tem um endereço privado. Ela falou direto com a API, em `10.0.3.17:8080`, enviou `X-Forwarded-Host: atacante.example`, e o Tomcat acreditou. É o experimento da Seção 15.7, e a razão de a estratégia ter ficado fora do `application.yml`.

**c) Restringir a lista de *proxies* de confiança ao balanceador.**

```yaml
server:
  forward-headers-strategy: native
  tomcat:
    remoteip:
      internal-proxies: "10\\.0\\.1\\.(10|11)"   # só os endereços do balanceador
```

A propriedade é uma expressão regular com os endereços de onde os cabeçalhos podem vir. Uma requisição direta, de qualquer outra máquina, tem os cabeçalhos ignorados. O balanceador, por sua vez, precisa **substituir** os quatro cabeçalhos, e não acrescentar aos que o cliente enviou: o que o *proxy* não define, o cliente define.

**d) Fechar o caminho direto até a API.**

Regras de rede (grupos de segurança, *firewall*, uma sub-rede privada) que só aceitam conexões na porta 8080 vindas do balanceador. Ninguém mais alcança a API, e os cabeçalhos só podem ter sido escritos por ele. É a forma da Seção 15.7, em que a API não publica porta.

As duas exigem coisas diferentes. A correção na configuração exige **conhecer e manter** os endereços do balanceador, que em plataformas gerenciadas podem mudar sem aviso. A correção na topologia exige **controle da rede**, normalmente de outra equipe, com as regras versionadas e revisadas como código. O mais seguro é ter as duas: uma regra de rede esquecida não abre a porta, e um endereço de balanceador desatualizado não derruba ninguém.

### Pergunta 4 — A atualização de 10 segundos

**a) O PID 1 é o *shell*, e ele não repassa o sinal.**

Sem `exec`, o *script* roda em um `/bin/sh`, que fica como PID 1 e inicia o `java` como processo filho. O `docker stop` envia o `SIGTERM` ao PID 1. O *shell* não repassa o sinal ao filho, e a JVM nem fica sabendo que deveria parar. O Docker espera os 10 segundos do prazo e envia o `SIGKILL`, que mata tudo sem aviso. Daí os 10 segundos a mais e o código 137, que é 128 + 9: morto pelo `SIGKILL`. É a terceira linha da tabela da Seção 15.3.

**b) Depende do instante do `SIGKILL`, e nenhuma das respostas é boa.**

Durante os 10 segundos, a versão antiga continua atendendo como se nada estivesse acontecendo. O problema é a requisição em andamento no momento do `SIGKILL`:

- **Se a transação ainda não tinha sido confirmada**, o PostgreSQL percebe a conexão perdida e desfaz tudo. Nada fica no banco. Marina recebe um erro de conexão, ou um `502` do *proxy*.
- **Se a confirmação já tinha acontecido**, e só a resposta não saiu, a reserva existe e Marina não sabe. Se ela repetir o pedido, recebe `409 conflito-de-horario` contra a **própria** reserva (Pergunta 1 do Capítulo 1).

Com a parada graciosa, a JVM recebe o `SIGTERM`, deixa de aceitar conexões novas, termina a requisição de Marina, que recebe `201`, e sai.

**c) `exec`.**

A última linha do *script* passa a ser `exec java -jar reservas-0.0.1-SNAPSHOT.jar`. O `exec` substitui o processo do *shell* pelo do `java`, que herda o PID 1 e passa a receber os sinais.

**d) Com o PID 1, o tempo de parada e o código de saída.**

```text
$ docker top <contêiner>                # antes: sh e java; depois: só java
$ time docker stop <contêiner>          # depois: menos de um segundo
$ docker inspect <contêiner> --format '{{.State.ExitCode}}'
143                                     # 128 + 15: saiu pelo SIGTERM
```

O 143 é a prova de que a JVM recebeu o sinal e o tratou. Um teste mais completo repete o cenário da pergunta: dispara uma reserva e, durante ela, executa o `docker stop`; a resposta deve ser `201`, e a reserva deve estar no banco.

### Próximos Passos de Evolução

- **Partida mais rápida com CDS.** A forma extraída do JAR permite gerar, durante a construção da imagem, um arquivo de classes pré-processadas, com uma execução de treino da aplicação (`-XX:ArchiveClassesAtExit`), e usá-lo em toda partida (`-XX:SharedArchiveFile`). Nas versões mais novas da JVM, o mesmo caminho evolui para o *cache* AOT. Vale medir antes e depois, porque o ganho depende da aplicação.
- **Construção e publicação pela integração contínua.** A imagem é construída **depois** dos testes, recebe a versão do *commit* como *tag* e vai para um registro privado. É a garantia que a Análise de Trade-offs dos testes fora da imagem devolve.
- **Imagens de base fixadas pelo *digest***, e não só pela *tag*, para que a mesma construção dê a mesma imagem, com atualizações feitas de propósito, por um robô que abre *pull requests*.
- **Imagem assinada e com lista de componentes (SBOM)**, para que quem executa confira de onde ela veio e o que tem dentro.
- **Contêiner mais fechado**: sistema de arquivos só de leitura e nenhuma capacidade do *kernel* além das necessárias, no Compose. Uma imagem sem *shell* (*distroless*) vai além, ao preço de não ter como investigar um contêiner em execução.
- **Imagens para mais de uma arquitetura**, Intel e ARM, com o `docker buildx`, se a equipe ou a produção usar as duas.
