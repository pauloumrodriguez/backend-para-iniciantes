# Gabarito do Capítulo 3 — System Design: Monólito Modular vs. Microsserviços vs. Serverless

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

As respostas usam o mapa de módulos e as seis regras de dependência da Seção 3.2. Quando um cenário envolve horários, vale a convenção do Capítulo 2: fuso institucional de São Paulo (`-03:00`).

### Pergunta 1 — Três atalhos

As três propostas têm a mesma anatomia: cada uma resolve um problema real, economiza algumas horas hoje e, para isso, desrespeita uma regra do mapa de módulos. Nenhuma parece desastrosa sozinha, e é exatamente assim que uma _Big Ball of Mud_ se forma.

**a) O módulo `sala` usa diretamente o acesso a dados de `reserva` para verificar a RN11.**

_Regras violadas._ A regra 1, porque as dependências entre módulos de domínio seguem o domínio, e `sala` passaria a depender de `reserva`. A regra 6, porque `reserva` já depende de `sala`, e a nova seta fecha um ciclo entre os dois. E a regra 2, porque a pergunta "esta sala tem reservas pendentes?" é justamente uma pergunta no sentido inverso, que deveria viajar pelo contrato de ocupação. A proposta também contraria a disciplina de leitura da Seção 3.2: `sala` não lê a tabela de reservas diretamente.

_Risco concreto._ Repare que o risco **não** é de concorrência: a consulta continuaria acontecendo na mesma transação e sob a mesma trava da sala, e o RNF01 seguiria protegido. O risco está no **significado**. "Reserva pendente" tem uma definição precisa, que pertence ao módulo `reserva`: status `CONFIRMADA` e `fim > agora`, o que inclui as reservas **em andamento**. Ao montar a pergunta por conta própria, ou ao reaproveitar uma consulta de reservas escrita para outro propósito, o módulo `sala` pode facilmente usar `inicio > agora` (só as futuras). Com esse deslize, Ana conseguiria desativar a sala 3 às 9h de quinta-feira com Rafael lá dentro, numa reunião que vai até as 10h: exatamente o caso que a Pergunta 3 do Capítulo 2 mostrou que **precisa** contar. Além disso, qualquer mudança futura na persistência de `reserva`, como um novo status na v2, alteraria silenciosamente o comportamento da RN11 em outro módulo, e os testes de `sala` passariam a exigir as tabelas e o acesso a dados de `reserva`.

_Reescrita._ Ao desativar a sala, o serviço de `sala` trava a sua própria linha, faz a pergunta do contrato de ocupação ("esta sala tem reservas pendentes?") e só então grava. A implementação do contrato vive em `reserva`, ao lado das outras perguntas que usam a mesma definição de "pendente" (RN14 e RN15). Uma definição, um dono.

**b) A fórmula de sobreposição da RN07 é copiada para uma classe utilitária em `comum`.**

_Regras violadas._ A regra 3: `comum` não guarda regras de negócio, e uma fórmula que decide se duas reservas conflitam é a regra de negócio mais importante do sistema. A regra prática 3 da caixa sobre a _Big Ball of Mud_: cada regra tem um único dono e é implementada em um único lugar; quem precisa dela chama o dono e nunca copia. E, indiretamente, a regra 2: a consulta de disponibilidade deveria perguntar ao contrato de ocupação "quais salas estão ocupadas neste intervalo?".

_Risco concreto._ Duas implementações da mesma regra divergem; a única dúvida é quando. Suponha que, na v2, a instituição passe a exigir 15 minutos de intervalo para limpeza entre reservas da mesma sala. A equipe altera a RN07 no módulo `reserva` e esquece a cópia em `comum`. A partir daí, a consulta de disponibilidade anuncia a sala 3 como livre das 11h às 12h, logo depois de uma reunião que termina às 11h; o cliente faz exatamente o que a API sugeriu e recebe `409 Conflict` com `"regra": "RN07"`. A mesma pergunta passou a ter duas respostas, conforme a rota, e o RNF04 (previsibilidade de erros) foi violado sem que nenhum teste da RN07, isoladamente, falhasse. A divergência no sentido oposto também é possível: a disponibilidade esconde salas que estão livres, e elas ficam ociosas sem que ninguém perceba.

_E a_ exclusion constraint _da V5, que também codifica a RN07?_ É uma redundância **deliberada**, de outra natureza: está documentada, vive no banco como última linha de defesa, nunca é a fonte de uma resposta ao cliente e é verificada pelos mesmos testes de integração que verificam o lock (Capítulo 12). A cópia em `comum` é uma segunda fonte da verdade, sem dono e sem teste que a amarre à primeira.

_Reescrita._ O serviço de `sala` valida o intervalo com as regras de período, lista as salas ativas e pergunta ao contrato de ocupação quais delas estão ocupadas no intervalo. A implementação do contrato, em `reserva`, usa o mesmo predicado de sobreposição que a regra de conflito, no mesmo módulo, de preferência na mesma consulta do repositório.

**c) Um relatório administrativo no módulo `usuario` altera diretamente para `CANCELADA` as reservas futuras de usuários desativados.**

_Regras violadas._ As regras 1 e 6: `usuario` passaria a depender de `reserva`, que já depende de `usuario`, criando mais um ciclo. E a regra de propriedade dos dados: só o módulo `reserva` grava na tabela de reservas, porque é ele quem aplica o ciclo de vida (RN09) e a auditoria (RN10) que acompanham cada gravação.

_Riscos concretos._ São vários, e o primeiro é instrutivo:

- **A versão ingênua nem funciona.** Um `UPDATE` que mude apenas o status é recusado pelo banco, pela restrição `ck_reservas_cancelamento_coerente` (V3): uma reserva cancelada precisa ter motivo, instante e autor. A defesa em profundidade fez o seu trabalho. O perigo está no "conserto" apressado: preencher um motivo genérico ("cancelada pelo relatório") e usar como autor o `id` do primeiro administrador. A partir daí, a trilha de auditoria **mente**: Ana aparece como autora de cancelamentos que nunca fez, e o RNF03 (auditabilidade) está comprometido de um jeito que nenhum teste detecta.
- **O ciclo de vida é ignorado.** Sem a RN09, um filtro descuidado alcança reservas já canceladas e sobrescreve o motivo e o autor do cancelamento original, apagando histórico.
- **A concorrência também.** O cancelamento oficial trava a linha da reserva antes de decidir (Capítulo 11). O relatório, ao gravar por fora desse caminho, reabre a porta para a atualização perdida que o lock fechou.
- **Um "relatório" que escreve** é um sinal de alerta por si só. Se ele for exposto como um `GET`, viola a semântica de método seguro do Capítulo 1: uma nova tentativa automática, ou um simples pré-carregamento, cancela reservas.

Vale ainda perguntar por que esse relatório seria necessário. A RN15 recusa a desativação de um usuário com reservas pendentes; reservas futuras de usuários inativos só surgem pela janela residual discutida na Pergunta 4 do Capítulo 2, o caso de Carlos. A ferramenta para esse caso raro já existe: o administrador localiza a reserva e a cancela pela rota oficial, com motivo.

_Reescrita._ O relatório é uma **consulta somente leitura** no módulo `reserva`, porque é um relatório sobre reservas, e `reserva` pode ler dados de usuários, na direção permitida. O cancelamento de cada reserva encontrada segue pela rota oficial, `PATCH /api/v1/reservas/{id}/cancelamento`, com motivo e com o administrador autenticado como autor. Se a instituição um dia quiser que a desativação de uma conta cancele automaticamente as reservas, isso é uma **mudança de regra de negócio** (hoje a RN15 recusa a desativação), e a direção correta seria a inversa da proposta: `usuario` anuncia o fato "esta conta foi desativada", e `reserva` reage cancelando pelo seu próprio ciclo de vida. É a mesma ideia que a Pergunta 4 desenvolve.

**Os sintomas em seis meses, se as três propostas fossem aceitas.** Todos os cinco sintomas da caixa da Seção 3.2 apareceriam:

- **Ciclos:** `sala ⇄ reserva` e `usuario ⇄ reserva`. Os três módulos de domínio passam a formar um único bloco emaranhado, que não pode ser compreendido, testado ou extraído por partes.
- **Mudanças em cascata:** alterar a definição de "pendente" ou a RN07 exige mexer em `reserva`, `sala` e `comum`, e alguém sempre esquece um deles.
- **Regras sem dono:** à pergunta "quem garante que todo cancelamento registra motivo e autor?", a resposta honesta passa a ser "depende de por onde o cancelamento entrou".
- **Um `comum` que só cresce:** depois da fórmula da RN07, o próximo candidato natural é uma verificação de horário de funcionamento, e a base do grafo começa a acumular regras.
- **Testes que exigem o sistema inteiro:** nenhum módulo de domínio funciona sem os outros dois.

A esses, somam-se dois sintomas que chegam pelos usuários: reclamações "intermitentes" de que a disponibilidade anuncia salas que a criação recusa, e registros de auditoria em que ninguém confia. Nenhum dos atalhos economizou tempo de verdade. O tempo poupado na entrega é pago, com juros, em cada mudança seguinte, e é essa a definição de **dívida técnica**.

### Pergunta 2 — A divisão em serviços

**a) A intercalação que aceita as duas operações.**

Partimos de uma sala 3 sem reservas pendentes (por exemplo, depois que Ana transferiu as reuniões, como na Pergunta 3 do Capítulo 2). Cada serviço verifica as suas regras corretamente, dentro da sua própria transação:

| Instante | Ana desativa a sala 3 (Serviço de Salas)                                            | Marina reserva a sala 3 (Serviço de Reservas)                                                                                                             |
| :------: | :---------------------------------------------------------------------------------- | :-------------------------------------------------------------------------------------------------------------------------------------------------------- |
|    t1    | Pergunta ao Serviço de Reservas: "a sala 3 tem reservas pendentes?". Resposta: não. |                                                                                                                                                           |
|    t2    |                                                                                     | Pergunta ao Serviço de Salas: "a sala 3 está ativa? qual a capacidade?". Resposta: ativa, 10 lugares.                                                     |
|    t3    |                                                                                     | Verifica conflitos no banco de reservas (RN07): nenhum. Grava a reserva de segunda-feira, das 14h às 15h, com 8 participantes, e confirma: `201 Created`. |
|    t4    | Grava `ativa = false` no banco de salas e confirma: `204 No Content`.               |                                                                                                                                                           |

Estado final: a sala 3 está inativa e tem uma reserva confirmada para segunda-feira. A **RN11** foi violada (uma sala foi desativada com reserva pendente), e o propósito da **RN06** também: existe agora uma reserva confirmada em uma sala inativa, porque a verificação da RN06 foi feita sobre um estado que deixou de valer antes de a reserva produzir efeito. A mesma estrutura, com uma redução de capacidade no lugar da desativação, produz uma sala de 6 lugares com uma reunião de 8 pessoas (RN14).

É o _write skew_ do Capítulo 2, agora espalhado por dois bancos: as duas operações leem dados que se sobrepõem (o estado da sala 3 e as suas reservas), cada uma verifica uma condição e cada uma grava um item diferente, em um banco diferente. Nenhuma trava ajuda, porque não há trava **comum**. O Serviço de Salas pode travar a sala 3 no seu banco, mas o fluxo de Marina nunca passa por essa trava: ele apenas **perguntou** pela rede, e a resposta é um retrato que pode envelhecer no caminho. Para que a trava protegesse as duas operações, ela precisaria ser mantida durante a chamada de rede e a gravação no outro banco, e isso é, por definição, uma transação distribuída. Note também que, se t4 tivesse acontecido antes de t2, Marina receberia um `422` correto pela RN06. O defeito depende da ordem exata dos eventos, e por isso é intermitente e difícil de reproduzir, como quase todo defeito de concorrência em sistemas distribuídos.

**b) A RN07 dentro do Serviço de Reservas.**

**Sim, ela ainda pode ser garantida**, porque tudo o que ela lê e grava (as reservas de uma sala) mora no mesmo banco. O que muda é o mecanismo. O livro protege a RN07 travando a **linha da sala**, e essa linha agora mora em outro banco. O Serviço de Reservas precisaria de um ponto de serialização próprio, por exemplo:

- promover a _exclusion constraint_ da V5 de defesa em profundidade a **garantia principal** da RN07, inteiramente local ao banco de reservas;
- manter, no banco de reservas, uma linha por sala apenas para servir de cadeado, criada e atualizada a partir de mensagens do Serviço de Salas;
- ou recorrer ao isolamento `SERIALIZABLE`, com novas tentativas quando o banco abortar uma transação.

O preço aparece em três lugares. Primeiro, a **garantia combinada se fragmenta**: hoje, uma única trava protege a RN06, a RN07, a RN11, a RN13 e a RN14 ao mesmo tempo; depois da divisão, a RN07 continua local, mas a RN06 e a RN13 dependem de dados remotos, e a RN11 e a RN14 ficam no outro serviço, sem enxergar as reservas na mesma transação. Segundo, a **integridade referencial** deixa de ser garantida pelo banco: `reservas.sala_id` não pode ser uma chave estrangeira para uma tabela de outro banco, e uma reserva pode passar a apontar para uma sala que não existe. Terceiro, a **disponibilidade fica acoplada**: se o Serviço de Salas estiver fora do ar, ninguém consegue criar reservas, a menos que o Serviço de Reservas guarde uma cópia dos dados das salas, o que leva ao item (d).

**c) Uma Saga para a criação de uma reserva.**

| Passo | Serviço  | Transação local                                                                                                                                                                                                           | Compensação                                            |
| :---: | :------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | :----------------------------------------------------- |
|   1   | Reservas | Verifica a RN07 localmente e grava a reserva com um novo status, `PENDENTE`, que já ocupa o horário.                                                                                                                      | Marcar a reserva como cancelada (ou rejeitada).        |
|   2   | Salas    | Trava a sala, verifica se está ativa (RN06) e se comporta os participantes (RN13) e registra localmente a ocupação ("reserva X, segunda-feira, 14h às 15h, 8 participantes"), para que a RN11 e a RN14 possam enxergá-la. | Remover o registro de ocupação.                        |
|   3   | Reservas | Muda o status de `PENDENTE` para `CONFIRMADA`.                                                                                                                                                                            | Último passo: se falhar, compensam-se os passos 2 e 1. |

Se o passo 2 falhar, porque a sala está inativa, não comporta os participantes ou o Serviço de Salas não responde, executa-se a compensação do passo 1.

Repare em quanto o domínio mudou para acomodar a Saga. Surgiu um status que a v1 não tem (o `CHECK` de `status` só aceita `CONFIRMADA` e `CANCELADA`), e com ele uma decisão difícil: uma reserva `PENDENTE` bloqueia o horário para a RN07? Se não bloquear, duas reservas pendentes para o mesmo horário podem ser ambas confirmadas, e o _double booking_ volta. Se bloquear, uma reserva que será rejeitada segundos depois recusa pedidos legítimos enquanto existe. O Serviço de Salas passou a guardar uma cópia parcial das reservas, que também precisará ser atualizada a cada reagendamento e cancelamento, com mais Sagas. E o contrato HTTP mudou: ou o `POST` responde antes de a Saga terminar, com `202 Accepted` e um recurso de acompanhamento que o cliente consulta depois, ou a requisição fica aberta esperando todos os passos, com mais latência e o risco da "resposta que se perdeu" do Capítulo 1.

_Estados intermediários visíveis._ A Saga não tem isolamento, o "I" de ACID. Durante a execução, Marina vê em `GET /api/v1/reservas/minhas` uma reserva `PENDENTE` que pode desaparecer; a agenda da sala 3 mostra ocupado um horário que talvez fique livre; e Rafael, ao tentar a sala 3 no mesmo horário, recebe `409` (RN07) por causa de uma reserva que será compensada. Ele foi recusado por um fantasma.

_Efeito na auditoria (RN10)._ Compensar não é desfazer. A reserva rejeitada fica no histórico como criada e cancelada, com um motivo como "sala inativa", embora, para o negócio, ela nunca tenha existido; estatísticas de cancelamento passam a misturar decisões de pessoas com falhas de coordenação. E há um problema de autoria: a RN10 exige um autor para todo cancelamento, e a restrição `ck_reservas_cancelamento_coerente` exige `cancelado_por_id` preenchido. Quem cancelou? Nenhum usuário. As saídas são um "usuário do sistema" fictício, um relaxamento da restrição ou um novo status (`REJEITADA`) para separar compensações de cancelamentos, todas mudanças no domínio causadas exclusivamente pela infraestrutura. A lição é que uma Saga não é uma transação distribuída mais barata: é um **processo de negócio com desfazimentos explícitos**, e o domínio passa a carregar as marcas desse processo.

**d) Uma cópia do status das salas no Serviço de Reservas.**

O cenário concreto é a dor de Ana que abriu o Capítulo 2: "quando a gente fecha uma sala para reforma, descobre na véspera que havia reuniões marcadas nela". Quinta-feira, 10h30: uma infiltração no teto obriga Ana a desativar a sala 3. O Serviço de Salas aceita (não há reservas pendentes, segundo a sua visão) e publica a mensagem "sala 3 desativada". O componente que entrega as mensagens está lento, ou o consumidor no Serviço de Reservas está fora do ar durante uma implantação, e a mensagem leva 15 minutos para chegar. Nesses 15 minutos, o Serviço de Reservas consulta a sua cópia, vê a sala 3 ativa e aceita três reservas para a semana seguinte, entre elas uma de Marina para segunda-feira às 14h. Quando a mensagem chega, a cópia é corrigida, mas as reservas continuam lá. Na segunda-feira, às 14h, a equipe de Marina está diante de uma sala interditada.

Por que isso é especialmente grave para salas físicas:

- **O recurso é físico, exclusivo e datado.** O erro se materializa como pessoas diante de uma porta, em um horário que passa; não há como "mesclar" ou ajustar depois. Compare com um contador de curtidas que aparece com segundos de atraso (ninguém é prejudicado) ou com um preço desatualizado em um catálogo de comércio eletrônico, que é revalidado no fechamento do pedido. No nosso domínio, a reserva **é** o fechamento do pedido: não há um passo posterior que corrija a leitura.
- **"Eventual" não tem prazo garantido.** Quer dizer "em breve, se nada mais der errado". Com o entregador de mensagens fora do ar, a janela pode durar horas.
- **A violação é silenciosa.** Nada sinaliza o problema no momento em que ele acontece. Detectá-lo exige um processo de reconciliação que procure reservas em salas inativas e as cancele, com motivo e aviso aos donos. Mas isso muda a natureza da RN11, que deixa de **impedir** e passa a **detectar e reparar**: uma mudança de regra de negócio, e justamente a que a RN11 existia para evitar.

O atraso no sentido contrário, uma reativação que demora a chegar à cópia, produz apenas recusas indevidas (`422`, RN06): irritantes, mas inofensivas. A assimetria mostra onde mora o risco: na direção em que a cópia diz "pode" quando a verdade já é "não pode".

### Pergunta 3 — Segunda-feira, 8h, sem servidores

**a) As conexões e as respostas.**

Como cada instância nova leva alguns segundos para iniciar, as requisições que chegam durante esse tempo não encontram instâncias livres, e a plataforma cria ainda mais instâncias. Com 400 requisições concentradas em torno das 8h, centenas de instâncias passam a existir ao mesmo tempo, e cada uma abre a sua própria conexão. O PostgreSQL aceita no máximo 100 conexões simultâneas na configuração padrão (na prática, um pouco menos, porque algumas ficam reservadas para a administração do banco). Atingido o limite, as tentativas seguintes são **recusadas imediatamente**, com o erro "há clientes demais".

As respostas dependem da sorte de cada requisição:

- As que conseguiram uma conexão seguem normalmente: `200 OK` para a disponibilidade; `201 Created`, `409` ou `422` para as criações, conforme as regras.
- As que tiveram a conexão recusada falham com um erro inesperado. Se a falha acontecer dentro do código da função, o tratamento global de erros do livro a converte em `500 Internal Server Error`, com o `ProblemDetail` genérico que o livro reserva para falhas inesperadas (Capítulos 1 e 11). Se acontecer na inicialização da instância, ou se a função estourar o tempo limite da plataforma, quem responde é o _gateway_ da plataforma, com um erro genérico próprio (como `502`, `503` ou `504`), fora do contrato `ProblemDetail`: o RNF04 também é violado.

Quem falha é aleatório: uma consulta de disponibilidade pode falhar enquanto uma criação para outra sala funciona. E os clientes que recebem erro tentam de novo, aumentando a carga no pior momento. Há um efeito ainda mais confuso: uma criação que foi confirmada no banco, mas cuja resposta se perdeu no estouro de tempo do _gateway_, será repetida pelo cliente e receberá `409` (RN07) por conflitar com... a própria reserva. É a "resposta que se perdeu" da Pergunta 1 do Capítulo 1, agora em escala.

**b) As 60 requisições para a sala 3.**

As 60 precisam da trava da mesma linha, a da sala 3, e por isso se enfileiram. A primeira cria a reserva das 10h (`201`). Cada uma das seguintes, quando chega a sua vez, encontra o conflito e recebe `409` pela RN07, ou desiste depois de 3 segundos de espera e recebe `409` por tempo limite de trava.

O agravante é que **cada requisição que espera continua segurando a sua conexão**. Até 59 conexões, mais da metade do limite do banco, ficam ocupadas sem fazer nada, todas paradas na mesma linha. A plataforma, por sua vez, vê funções demorando mais (até 3 segundos cada) e requisições acumuladas, e cria mais instâncias, que tentam abrir mais conexões, que esgotam o limite mais depressa. É um ciclo que se realimenta. E, com o banco sobrecarregado, até a transação que detém a trava fica mais lenta, de modo que mais esperas ultrapassam os 3 segundos.

Para ser justo com a comparação: no monólito, as mesmas 60 requisições também esperam pela mesma trava, e cada uma também ocupa uma conexão do pool enquanto espera. Uma linha muito disputada pode monopolizar o pool de uma instância. A diferença está nos limites. O banco nunca vê mais de 30 conexões (3 instâncias com pools de 10), as requisições excedentes esperam numa fila **dentro da aplicação** em vez de serem recusadas pelo banco, e cada `409` devolve a sua conexão rapidamente para a próxima da fila. A disputa existe nos dois modelos; no monólito, ela acontece dentro de limites que a equipe escolheu.

**c) O RNF01 foi violado?**

**Não.** A **correção** foi preservada: cada função que obteve uma conexão executou uma transação ACID local, com a trava da sala; no máximo uma reserva foi criada para a sala 3 às 10h; nenhuma regra de negócio foi violada; e nenhuma operação ficou pela metade, porque as que falharam foram desfeitas. O RNF01 diz que nenhuma combinação de requisições simultâneas pode produzir um estado que viole uma regra, e nenhuma produziu.

O que falhou foi a **disponibilidade**: muitas requisições legítimas receberam erros que não dizem nada sobre o mérito do pedido. A distinção é clássica. Correção é a garantia de que o sistema **nunca diz "sim" quando deveria dizer "não"**; disponibilidade é a garantia de que ele **responde**. Um sistema que recusasse todas as requisições seria perfeitamente correto e completamente inútil. A lista de requisitos do livro não tem um RNF de disponibilidade, mas ele está implícito: um sistema de reservas que falha justamente na segunda-feira às 8h, quando é mais necessário, falha com os seus usuários. Note a diferença entre o `409` e o `500`: o `409` por tempo limite de trava é uma resposta prevista e documentada, o sistema se protegendo; o `500` por falta de conexões é uma falha de capacidade que nenhum cliente consegue interpretar.

**d) Duas atenuações.**

**Um intermediário de conexões** (_connection pooler_) fica entre as funções e o PostgreSQL. Ele mantém poucas conexões reais com o banco e as empresta às funções apenas durante cada transação.

- _Resolve:_ o banco nunca ultrapassa o número de conexões configurado; o excedente espera numa fila do intermediário, em vez de ser recusado.
- _Custa:_ um componente a mais para operar, dimensionar, monitorar e pagar, um salto a mais de latência e um novo ponto único de falha, que precisa de redundância. O empréstimo por transação impõe restrições: configurações de **sessão** deixam de funcionar. O desenho do livro sobrevive, porque o tempo limite de trava usa `SET LOCAL lock_timeout`, que vale apenas para a transação (Capítulo 11). E as funções que esperam na fila do intermediário continuam em execução, consumindo o limite de concorrência da plataforma e sendo cobradas pelo tempo parado.

**Instâncias pré-aquecidas** (_provisioned concurrency_) mantêm um número fixo de instâncias já iniciadas.

- _Resolve:_ a inicialização a frio, até esse número de requisições simultâneas. Como o pico de segunda-feira é previsível, o aquecimento pode até ser agendado.
- _Custa:_ paga-se pelas instâncias paradas, o que anula boa parte do argumento econômico do modelo; acima do número provisionado, a inicialização a frio volta. E as conexões **não** são resolvidas: instâncias aquecidas podem manter conexões abertas mesmo ociosas, ocupando vagas do banco. Sem o intermediário, o pré-aquecimento pode até piorar a exaustão.

**A comparação com o monólito.** Combine as duas atenuações e o resultado é um conjunto fixo de processos sempre iniciados, com uma fila limitada de conexões diante do banco. É, peça por peça, o que o monólito modular já oferece: instâncias de longa duração (sem inicialização a frio), um pool por instância (conexões limitadas), uma fila dentro da aplicação, com tempo limite, e escala por instâncias acrescentadas deliberadamente. O _serverless_ chega ao mesmo lugar com dois componentes a mais e cobrança por execução.

Uma regra prática fica dessa pergunta, e vale também para o monólito: **instâncias × tamanho do pool deve ficar abaixo do limite de conexões do banco, com folga** para _migrations_ e administração. Três instâncias com pools de 10 somam 30 conexões, bem abaixo de 100. Doze instâncias com pools de 10 somariam 120, e o monólito sofreria o mesmo problema. A vantagem do monólito não é ser imune; é que a conta é explícita e está nas mãos da equipe.

### Pergunta 4 — Notificações por e-mail

**a) Por que não enviar o e-mail dentro da transação do cancelamento.**

Há três razões, e cada uma bastaria sozinha.

1. **A trava ficaria presa ao e-mail.** O cancelamento trava a linha da reserva e só a libera no _commit_ (Capítulo 11). Se o serviço de e-mail levar 8 segundos para responder, a reserva fica travada por 8 segundos: um reagendamento simultâneo da mesma reserva espera 3 segundos e recebe `409` por tempo limite. A conexão com o banco também fica ocupada o tempo todo, e bastam alguns envios lentos para esgotar o pool de 10 conexões de uma instância. Por isso o Capítulo 11 exige transações curtas e **nenhuma chamada externa enquanto uma trava é mantida**.
2. **A falha do e-mail derrubaria o cancelamento.** Se o serviço de e-mail estiver fora do ar e o envio lançar uma exceção, a transação é desfeita: o administrador não consegue cancelar uma reserva porque um servidor de e-mail está indisponível. A disponibilidade do núcleo passa a depender de um serviço periférico. E, se a equipe "resolver" isso ignorando o erro do envio, o aviso se perde em silêncio.
3. **Um e-mail enviado não pode ser desfeito.** Se o envio acontecer antes do _commit_ e a transação for desfeita depois (o _commit_ falhou, a conexão caiu, uma restrição do banco foi violada), Marina recebe "sua reserva foi cancelada", e a reserva continua `CONFIRMADA`. Talvez ela libere a equipe e procure outra sala. O _rollback_ desfaz as gravações no banco, mas não alcança mensagens já enviadas ao mundo: o e-mail está fora da fronteira ACID.

A regra que resulta é simples: **efeitos colaterais fora do banco acontecem depois do _commit_, nunca durante a transação.**

**b) Um módulo `notificacao` dentro do monólito.**

O módulo `notificacao` depende de `reserva`, para saber dos cancelamentos, e de `usuario`, para descobrir o nome e o e-mail do dono da reserva. Nenhum módulo depende de `notificacao`: ele entra no topo do grafo, acima de `reserva`, e o mapa continua sem ciclos.

```text
          notificacao
           │       │
           ▼       │
        reserva    │
         │    │    │
         ▼    ▼    ▼
       sala   usuario
```

**Por que `reserva` não deve depender de `notificacao`.** Primeiro, porque essa seta faria o núcleo estável depender de uma periferia volátil. Notificações mudam com frequência (textos, canais como SMS ou aplicativos de mensagem, provedores, quem deve ser avisado), e cada mudança passaria a tocar o módulo que carrega as garantias do RNF01. Segundo, porque é o caminho natural para o erro do item (a): quem chama o envio de dentro do cancelamento acaba chamando-o dentro da transação. Terceiro, porque impediria a extração do item (c): `reserva` teria uma dependência direta de algo que queremos tirar do monólito.

Em vez de chamar, `reserva` **anuncia um fato**, nos seus próprios termos: "a reserva 42 foi cancelada por Ana, às 10h12, com o motivo X". Ela não sabe quem escuta. É a mesma inversão dos contratos do Capítulo 3: quem tem a informação declara a sua forma, e a periferia se adapta. A **política** de notificação também fica em `notificacao`: `reserva` anuncia todo cancelamento, e `notificacao` decide que só avisa o dono quando o autor do cancelamento for outra pessoa, um administrador.

**Como garantir que nenhum cancelamento confirmado fique sem aviso, mesmo com uma queda logo após o _commit_.** A primeira ideia é processar o anúncio em memória, depois do _commit_; os _frameworks_ oferecem mecanismos para isso. Ela resolve o item (a): nenhum e-mail sai antes da confirmação, e um _rollback_ não gera e-mail. Mas o anúncio vive apenas na memória da instância: se ela cair entre o _commit_ e o envio, o anúncio se perde, e o cancelamento fica sem aviso.

A solução é registrar o anúncio **no banco, na mesma transação do cancelamento**. É o padrão da **caixa de saída transacional** (_transactional outbox_):

1. Na transação do cancelamento, o módulo `reserva` grava, além da reserva cancelada, uma linha numa tabela de eventos que é sua (por exemplo, `eventos_reserva`, com um identificador único, o tipo do evento e os dados do cancelamento). A atomicidade garante que as duas gravações acontecem juntas ou não acontecem.
2. Depois do _commit_, um processo periódico do módulo `notificacao` lê os eventos ainda não tratados, envia os e-mails e registra o seu progresso numa tabela **própria** (por exemplo, `notificacoes_enviadas`, com o identificador do evento). A propriedade dos dados é preservada: `reserva` grava os eventos; `notificacao` grava o seu controle.
3. Se o servidor cair logo após o _commit_, o evento está no banco. Na reinicialização, o processo o encontra pendente e envia o aviso.

O preço é a entrega **pelo menos uma vez** (_at-least-once_): se a queda acontecer depois do envio do e-mail e antes do registro do progresso, o evento será tratado de novo. É o tema do item (d). O aviso também chega com algum atraso, de segundos a um minuto, conforme a frequência do processo. Aqui, ao contrário da Pergunta 2(d), a consistência eventual é perfeitamente aceitável: um e-mail que chega um minuto depois não coloca ninguém diante de uma porta errada.

**c) Por que `notificacao` é um bom primeiro candidato à extração.**

- **Não participa das garantias do RNF01.** Nenhuma regra lê notificações para decidir uma gravação, e nenhuma gravação do núcleo depende delas. Tirá-las da transação não custa nada em correção. Com `sala` e `reserva` acontece o oposto: a mesma trava protege regras dos dois módulos, e separá-los reabre todos os problemas da Pergunta 2.
- **A comunicação já é assíncrona e em um só sentido.** `notificacao` consome fatos, e `reserva` nunca espera por ela. A distância de uma rede entre os dois não quebra nada.
- **O perfil operacional é diferente.** O módulo depende de um provedor externo, lida com novas tentativas e limites de envio e pode ficar fora do ar por horas sem afetar as reservas. Aqui, o isolamento de falhas, um dos benefícios dos microsserviços listados na Seção 3.3, é real.
- **As setas já apontam para fora.** Como `notificacao` depende do núcleo e o núcleo não depende dela, a extração corta apenas setas que saem do módulo extraído. É a "apólice de seguro" da Seção 3.2 sendo usada.

As condições para que a extração não afete o núcleo transacional:

1. A comunicação é **apenas assíncrona e em um só sentido**: o núcleo nunca chama o serviço de notificações nem espera por ele.
2. O evento continua sendo **registrado na mesma transação local** do cancelamento (caixa de saída) e só depois entregue ao serviço, por um intermediário de mensagens ou por uma leitura dos eventos pendentes. As garantias do núcleo permanecem locais.
3. O serviço **não lê nem grava as tabelas do núcleo**. O evento carrega tudo de que ele precisa. Isso inclui dados pessoais, como o e-mail do dono, o que exige cuidado com a LGPD (Próximos Passos do Capítulo 2).
4. **A falha do serviço não se propaga**: com ele fora do ar, os eventos se acumulam e são entregues depois, e o cancelamento continua respondendo `204 No Content`.
5. O consumidor é **idempotente**, o assunto do item (d).

É exatamente a situação prevista na cláusula "Quando revisitar" do ADR-001: integrações assíncronas que não participam das garantias do RNF01.

**d) O mesmo aviso recebido mais de uma vez.**

_Consequência._ Marina recebe dois ou mais e-mails idênticos dizendo que a sua reserva foi cancelada. No mínimo, é irritante e confuso ("foram duas reservas?"), e corrói a confiança no sistema. Em outros domínios, a duplicação custa caro: um SMS cobrado em dobro, uma cobrança repetida.

_Por que acontece._ Em uma rede que falha, quem envia uma mensagem e não recebe a confirmação de entrega não sabe se ela se perdeu na ida ou se foi a confirmação que se perdeu na volta, e a única forma de não perder mensagens é reenviar. Entregar **exatamente uma vez**, através de uma rede não confiável, não é possível. O que se consegue é um **efeito** de exatamente uma vez, tornando o tratamento idempotente.

_Como a idempotência resolve._ Pela definição do Capítulo 1, uma operação idempotente produz o mesmo estado, seja executada uma ou várias vezes. Cada evento carrega um **identificador único**, o da linha na caixa de saída. O serviço de notificações registra os identificadores já tratados, com uma restrição de unicidade, na mesma transação local em que marca o aviso como enviado. Ao receber um identificador já registrado, ele confirma o recebimento e não faz mais nada. É a mesma ideia do cabeçalho `Idempotency-Key` dos Próximos Passos do Capítulo 1: a identidade da operação viaja com ela, e quem a recebe consegue reconhecer uma repetição.

Resta uma sutileza honesta: o envio do e-mail em si acontece fora da transação do serviço de notificações. Se o serviço cair entre enviar e registrar, uma duplicata ainda é possível. Muitos provedores de e-mail aceitam uma chave de idempotência por mensagem, e o identificador do evento serve para isso; na falta dela, a duplicata rara é aceita como um limite conhecido. A escolha entre "pelo menos uma vez, com deduplicação" e "no máximo uma vez" é, no fundo, de negócio: um e-mail repetido é um incômodo; um aviso de cancelamento que nunca chega significa alguém se deslocando para uma reunião que não existe mais.

### Próximos Passos de Evolução

- **Testes de arquitetura automatizados.** As seis regras de dependência da Seção 3.2 podem virar testes que quebram o _build_ quando violados. Bibliotecas como o ArchUnit, para Java, expressam regras como "nenhuma classe de `sala` depende de `reserva`" ou "não há ciclos entre os módulos". O Spring Modulith, projeto do ecossistema Spring, vai além: reconhece os módulos pela estrutura de pacotes, verifica as dependências entre eles e gera a documentação do mapa de módulos. É a forma de a disciplina deixar de depender apenas da memória da equipe.
- **Eventos entre módulos e caixa de saída transacional.** O desenho da Pergunta 4 generaliza-se: módulos que se comunicam anunciando fatos registrados na mesma transação que os produziu. O Spring Modulith oferece um registro persistente de publicações de eventos com esse propósito. Quando os consumidores saem do monólito, entra em cena um intermediário de mensagens, como RabbitMQ ou Kafka, com garantias e modos de falha próprios.
- **Extração gradual (_Strangler Fig_).** O padrão, batizado por Martin Fowler em referência a uma figueira que cresce envolvendo a árvore hospedeira até substituí-la, troca um sistema aos poucos: uma funcionalidade por vez é extraída, as requisições são redirecionadas gradualmente, e o monólito encolhe sem uma reescrita total. As notificações seriam a primeira funcionalidade natural.
- **Réplicas de leitura.** Cópias do banco que recebem as alterações do servidor principal com um pequeno atraso e atendem consultas pesadas, como a disponibilidade em horários de pico. O atraso é uma dose controlada de consistência eventual: aceitável para mostrar salas livres, **inaceitável** para as verificações que decidem gravações (RN06, RN07, RN11, RN13, RN14, RN15), que precisam ler o banco principal, sob trava.
- **Dimensionamento de conexões.** A conta da Pergunta 3, instâncias × pool abaixo do limite do banco, precisa ser refeita a cada mudança no número de instâncias. Quando esse número cresce muito, um intermediário de conexões, como o PgBouncer, passa a fazer sentido também para o monólito.
