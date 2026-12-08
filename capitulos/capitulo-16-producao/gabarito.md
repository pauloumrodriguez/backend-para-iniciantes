# Gabarito do Capítulo 16 — Preparando para o Mundo Real

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

### Pergunta 1 — O *heap* que "sobra"

**a) O núcleo mata o processo, e o contêiner entra em um laço de reinícios.**

Com 75% de 512 MiB, o *heap* pode crescer até 384 MiB. Fora dele, a Seção 16.3 mediu 245 MiB. A soma, 629 MiB, passa do limite. No uso de todo dia, nada acontece, porque o *heap* fica longe do teto. No primeiro pico que o encha, o núcleo do sistema operacional mata o processo com `SIGKILL`, sem aviso nem *log* da aplicação. O experimento que força o pior caso mostrou o resultado: o contêiner nem chegou a subir, com 9 reinícios em 55 segundos.

O problema aparece em três campos do `docker inspect`: `State.OOMKilled` em `true`, `State.ExitCode` em 137 e `RestartCount` crescendo.

**b) Porque o que precisa caber é o máximo, e não o uso de agora.**

Os 80 MB são uma fotografia de um momento calmo. A JVM não devolve memória para manter o *heap* pequeno: ela deixa o lixo acumular e o *heap* crescer até o teto antes de coletar com mais esforço. Sob carga, a memória que o processo reserva tende ao máximo configurado, qualquer que seja o "usado" de antes. A conta que decide é *heap* máximo mais memória fora do *heap* mais uma folga, e ela tem de fechar no pior caso, não no caso médio.

**c) Tudo o que estava na memória, e ele mesmo é um segredo.**

O *heap dump* é uma cópia de todos os objetos da aplicação: a senha do banco e o segredo dos *tokens* carregados nas propriedades, *tokens* de requisições em andamento, e-mails e *hashes* de senha das contas lidas, corpos de requisições. A Seção 16.2 avisou: ele deve ser tratado como um segredo. Os cuidados:

- **Onde ele é gravado.** Sem `-XX:HeapDumpPath`, o arquivo vai para o diretório de trabalho, `/app`, que pertence ao `root`; o usuário 10001 nem conseguiria gravá-lo. O caminho precisa apontar para um volume com dono 10001 e modo restrito, com espaço para um arquivo do tamanho do *heap*.
- **O que acontece com ele depois.** Analisado em uma máquina controlada, nunca enviado por *chat* ou anexado a um chamado, e apagado no fim.
- **Quando ele não vem.** A opção age no `OutOfMemoryError`, dentro da JVM. O `OOMKilled` do item a acontece **fora** dela, e não gera arquivo nenhum. Com 75%, a falha provável é justamente a que a opção não registra.

**d) A memória fora do *heap*, sob a mesma carga, e o pior caso de novo.**

O que fica fora do *heap* é quase fixo, e por isso o percentual seguro sobe com o limite. Mas o "quase" precisa ser medido: `docker stats` comparado às métricas de memória do Actuator (*heap*, Metaspace, código compilado) e ao número de *threads*, depois do mesmo volume de requisições. Com os números novos, a conta do item b, e então o experimento do pior caso (`-XX:InitialRAMPercentage` igual ao máximo, com `-XX:+AlwaysPreTouch`), conferindo `OOMKilled` e `RestartCount`. Com 245 MiB fora do *heap*, algo perto de 65% caberia em 1 GiB.

Há um detalhe a conferir: o coletor de lixo. Com 1 GiB e dois processadores, a JVM ainda escolhe o Serial (medido com `-XX:+PrintFlagsFinal`); o G1 só entra sozinho com mais memória. Se alguém trocar o coletor junto com o limite, a medição precisa ser refeita, porque o G1 usa mais memória fora do *heap*.

### Pergunta 2 — A sonda que reinicia tudo

**a) As três instâncias são reiniciadas sem parar, e demoram a voltar.**

Trinta segundos depois de o banco sair, a *liveness* falha três vezes nas três instâncias, e o orquestrador mata e reinicia todas. Reiniciadas, elas não sobem: a partida executa as *migrations* do Flyway, que precisam do banco. Cada falha de partida conta como mais um reinício, e o orquestrador passa a esperar cada vez mais entre as tentativas.

Quando o banco volta, as instâncias estão no meio dessas esperas, que podem chegar a minutos. No minuto seguinte, o serviço continua fora, sem nenhum defeito na aplicação. E, quando elas finalmente sobem, sobem juntas e frias, com a JVM ainda sem o código compilado (a primeira rajada da Seção 16.6 foi duas vezes mais lenta), diante dos clientes que acumularam tentativas. Com as sondas corretas, a Seção 16.4 mediu outra história: a API ficou viva, fora do tráfego, e estava pronta 9 segundos depois da volta do banco.

**b) *Liveness* em `/actuator/health/liveness`, *readiness* em `/actuator/health/readiness`.**

A *liveness* pergunta se o processo ainda consegue trabalhar, e a resposta para um "não" é reiniciar. A *readiness* pergunta se é hora de mandar tráfego, e a resposta para um "não" é esperar. Banco fora do ar é um motivo para esperar, e não para reiniciar: reiniciar a API não conserta o banco. Por isso só a *readiness* inclui o `db`. A `/actuator/health` sem sufixo agrega todos os indicadores, o banco inclusive, e é o engano do enunciado.

**c) Porque o Docker nunca reinicia um contêiner por estar `unhealthy`.**

No Docker, o estado de saúde é uma informação, usada pelo `depends_on` e por quem monitora. Quem reinicia é a política `restart: unless-stopped`, e ela só age quando o processo **termina**. A medição da Seção 16.4 mostrou isso: com o banco parado, a API ficou `unhealthy` aos 36 segundos, com zero reinícios. Em um orquestrador, a sonda de *liveness* é exatamente o gatilho de reinício, e é aí que o engano custa.

**d) As três tentativas do `healthcheck`, e a lição é que a sonda disputa os mesmos recursos.**

O estado só muda depois de três falhas seguidas, e uma falha isolada não teve efeito. A falha aconteceu porque a *readiness* consulta o banco, e para isso precisa de uma conexão do mesmo *pool* que estava esgotado. A sonda compete com as requisições que ela deveria avaliar, e falha pelo motivo que ela existe para relatar. Daí três cuidados: a sonda deve ser barata, ter prazo curto e tolerar falhas isoladas; e a *liveness* não deve depender de recurso compartilhado nenhum, ou uma saturação passageira viraria uma onda de reinícios, que pioraria a saturação.

### Pergunta 3 — A senha do banco trocada na ordem errada

**a) O banco continua com a senha antiga, e a API passa a usar a nova.**

O PostgreSQL só lê `POSTGRES_PASSWORD_FILE` na primeira inicialização de um volume vazio. O volume já existe, e a senha do usuário `reservas` está guardada dentro do banco; reiniciar o contêiner não muda nada. A API, na partida, lê o arquivo novo pelo `configtree:` e se apresenta com a senha nova. A autenticação falha (`password authentication failed for user "reservas"`), as *migrations* do Flyway não conseguem conectar, e a partida da aplicação falha.

Se a API **não** tivesse sido reiniciada, o defeito ficaria escondido: as conexões já abertas no *pool* continuariam funcionando, e o problema apareceria horas depois, quando o *pool* renovasse as conexões.

**b) Nada fica pronto, e o contador sobe.**

A aplicação termina na partida, antes de abrir a porta de gestão: a *readiness* não responde. A política `restart: unless-stopped` a inicia de novo, com esperas crescentes entre as tentativas, e o `RestartCount` aumenta a cada falha. O contêiner alterna entre partida e saída e nunca chega a `healthy`. Para os clientes, o nginx responde `503` com `Retry-After`. É o padrão que a Seção 16.4 mandou vigiar: um `RestartCount` crescendo significa uma aplicação que não para em pé.

**c) Primeiro o banco, depois o arquivo, depois a API.**

1. Gerar o valor novo em um arquivo temporário, com `umask 077`.
2. Mudar a senha **no banco**, com `ALTER ROLE reservas PASSWORD ...`, executado no contêiner do banco, lendo o valor do arquivo, e não da linha de comando. As conexões já abertas continuam funcionando.
3. Substituir `segredos/db_senha` pelo arquivo novo, com o mesmo dono e o modo 400.
4. Reiniciar a API, que monta o arquivo de novo e reconecta com a senha nova. O banco não precisa ser reiniciado.
5. Conferir a *readiness* em `200` e um *login* de verdade, e apagar o temporário.

**d) Porque só a API conhece o segredo dos *tokens*, e o preço é desconectar todo mundo.**

Não existe uma segunda parte que guarde o valor antigo e precise ser trocada antes. Basta trocar o arquivo e reiniciar a API, como a Seção 16.8 mediu. O preço: todos os *tokens* emitidos deixam de valer ao mesmo tempo, e cada pessoa precisa fazer *login* de novo, além dos segundos de `503` do reinício. A rotação com duas chaves (Apêndice B, Capítulo 10) elimina esse preço.

### Pergunta 4 — A segunda instância

**a) A conta fecha, e a abertura não fica mais rápida.**

Três instâncias com 10 conexões cada somam 30, mais as conexões de quem administra, dentro dos 100 do `max_connections`. Mas a abertura do auditório não depende de conexões. Todas as reservas disputam a **mesma linha** da sala, e só uma transação por vez avança nela. O experimento do *pool* de 30 já mostrou isso: no dia normal, nenhum ganho; no dia ruim, só a troca de parte dos `500` por `409 recurso-ocupado`. Três instâncias equivalem a esse *pool* de 30 dividido em três. Elas ajudam no que consome processador da API, como os cálculos de BCrypt dos *logins*, e na disponibilidade. A fila continua na linha da sala.

**b) Três decisões, pelo menos.**

- **Percentis.** Hoje, cada instância calcula os próprios percentis, e percentis não se somam: o p95 do sistema não é a média dos três p95. As instâncias precisam publicar histogramas, e o percentil passa a ser calculado por quem coleta.
- **Parada.** Com três instâncias, a troca de versão pode ser feita uma por vez, e os 9 segundos de `503` desaparecem, desde que o nginx deixe de enviar tráfego à instância que está parando e só a receba de volta quando ela estiver pronta.
- **Troca de segredo.** O segredo dos *tokens* precisa ser o mesmo nas três. Reiniciadas uma por vez com um segredo novo, durante a troca algumas aceitariam o *token* antigo e outras não, e o mesmo cliente receberia `200` e `401` alternados. A troca exige reiniciar todas juntas (com a interrupção de volta) ou a rotação com duas chaves.

**c) Porque ele não sabe se a primeira tentativa foi gravada.**

Um `POST` que falhou do ponto de vista do nginx (o tempo esgotou, a conexão caiu) pode ter sido confirmado no banco antes da falha. Repeti-lo em outra instância faria o pedido duas vezes. Por isso o nginx, por padrão, não repete métodos que não são idempotentes depois de enviá-los, e essa proteção não deve ser desligada.

Se repetisse, a trava e a restrição do Capítulo 8 garantiriam os **dados**: a segunda tentativa, para a mesma sala e o mesmo horário, encontraria a primeira já confirmada e seria recusada pela RN07. Nunca haveria duas reservas. Mas a **resposta** estaria errada: o cliente receberia `409 conflito-de-horario` por causa da própria reserva, e acreditaria que não conseguiu. A chave de idempotência (Apêndice B, Capítulo 1) resolve as duas coisas.

**d) Continua, e a busca precisa dizer onde procurar.**

O nginx cria o identificador e o envia à instância que atender, e o filtro, o MDC e o corpo de erro funcionam igual em cada uma. O que muda é a busca. Os *logs* das três instâncias precisam estar reunidos em um só lugar, e cada evento precisa dizer **qual** instância o escreveu. O *log* do nginx deve registrar também o endereço da instância que atendeu (a variável `$upstream_addr`), para que a primeira busca já diga onde fazer a segunda.

### Próximos Passos de Evolução

Os seis primeiros são os provisórios da Seção 16.10.

- **Duas instâncias atrás do *proxy*.** Um bloco `upstream` no nginx, com troca de versão uma instância por vez, guiada pela *readiness*. Com isso vêm os histogramas, a rotação com duas chaves e a busca de *logs* reunida (Pergunta 4).
- **Coleta, painel e alertas.** Um Prometheus lendo a porta de gestão pela rede interna, um painel com os quatro sinais e o contador de conflitos, e alertas para a lista da Seção 16.6: `recurso-ocupado` acima de zero, esperas no *pool*, p95 acima de um limite, `RestartCount` crescendo.
- **Histogramas.** `management.metrics.distribution.percentiles-histogram.http.server.requests: true` publica as faixas de tempo, e o percentil passa a ser calculado sobre todas as instâncias.
- **Endereço real e limite por conta.** O módulo `real_ip` do nginx, confiando só nos endereços do balanceador, devolve a cada cliente o seu balde. A proteção por conta pede um contador compartilhado e uma decisão de produto, porque bloquear uma conta é também uma forma de atacar o dono dela.
- **Agenda de *backup*, cópia externa e arquivamento contínuo.** A cópia diária agendada, cifrada e enviada para fora do servidor, com prazo de retenção e um ensaio de restauração periódico. Quando perder um dia for inaceitável, a cópia física com arquivamento do WAL, que restaura até um instante qualquer.
- **Migração para o Spring Boot 4.** Traz o Spring Framework 7, que corrige os dois achados triados, a nova geração do Jackson e mudanças na organização dos módulos. A rede de segurança é a suíte do Capítulo 14, e o instantâneo do contrato é o teste que vai acusar qualquer mudança no JSON.
- **O coletor de lixo, escolhido e medido.** Abaixo de dois processadores ou de cerca de 1,8 GB, a JVM escolhe o Serial; acima, o G1. Fixar o coletor explicitamente evita que uma mudança de limite troque o comportamento sem ninguém decidir, e as pausas ficam visíveis em `jvm_gc_pause_seconds`.
- **Rotação do segredo com duas chaves**, identificadas pelo campo `kid` do *token*, para trocar o segredo sem desconectar ninguém (Apêndice B, Capítulo 10).
- **Cofre de segredos**, quando houver vários servidores, exigência de auditoria ou segredos que expiram.
- **Rastreamento distribuído** com OpenTelemetry, quando uma requisição atravessar mais de um serviço.
