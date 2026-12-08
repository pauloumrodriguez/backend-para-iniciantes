# Gabarito do Capítulo 8 — Duas Pessoas, Uma Sala

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

### Pergunta 1 — O `synchronized`

**a) Em uma instância, quase; em duas, não.**

Em uma instância, o `synchronized` põe as chamadas a `criar` em fila dentro da JVM. Há uma brecha sutil: a transação é aberta e confirmada pelo intermediário do Spring, **fora** do método. A fila é liberada quando o método termina, e a transação só é confirmada depois. Nesse intervalo, o pedido seguinte entra, consulta os conflitos e não enxerga a reserva que ainda não foi confirmada. A janela é curta, e existe.

Em duas instâncias, cada uma tem o seu próprio monitor. Os pedidos de Marina e de Rafael, atendidos por instâncias diferentes, nunca esperam um pelo outro, e a corrida volta inteira.

**b) Esperam, e essa é a outra metade do problema.**

O `synchronized` em `criar` é uma fila **global**: um pedido para a sala 1 espera um pedido para a sala 5, embora os dois nunca pudessem conflitar. Na segunda-feira às 8h, todas as criações da instância passam uma de cada vez. A trava da sala põe em fila só quem disputa **a mesma sala**: pedidos para salas diferentes correm em paralelo.

**c) Porque é o único lugar que todas as instâncias compartilham.**

O sistema do Capítulo 7 pode rodar em várias instâncias, e um bloqueio na memória de uma instância não detém um pedido atendido por outra. O banco é o único estado comum, e por isso o ponto de espera tem de morar nele. A transação ainda dá à trava o prazo certo: ela vale até o *commit*, e não até o fim do método.

**d) A corrida de 20 rodadas.**

`doisPedidosIguaisUmVenceOOutroERecusado` dispara os dois pedidos em *threads* da mesma JVM, dentro da mesma aplicação, ou seja, **na única instância que o `synchronized` cobre**. Ele passaria em quase todas as execuções, e a brecha do item a só apareceria de vez em quando. O teste é honesto sobre o que mede: dois pedidos simultâneos **em um processo**. Não diz nada sobre dois processos, que é a situação da produção. Os testes que usam a `SessaoParalela`, ao contrário, falhariam: a "outra instância" ali é uma segunda conexão com o banco, que o `synchronized` não enxerga.

### Pergunta 2 — A trava no começo

**a) Continua.**

As regras de período dependem só do pedido e do relógio, e nenhum outro pedido muda a resposta delas. Rodá-las sob a trava não as torna erradas. A correção vem de verificar as regras de reserva e gravar sob a mesma trava, e isso continua acontecendo.

**b) Ele entra na fila, e pode receber a resposta errada.**

O pedido para o sábado, que antes era recusado na hora, sem tocar no banco, agora espera a vez na fila da sala. Se a espera passar de 3 segundos, ele recebe `409` do tipo `recurso-ocupado`, "tente novamente", para um pedido que **nunca** será aceito. Se a espera for curta, recebe a recusa certa, com atraso. Nos dois casos, ocupou uma conexão com o banco e fez os pedidos de trás esperarem mais, por nada.

**c) Os dois testes de unidade com dublês.**

- `criarTravaASalaDepoisDoPeriodoEAntesDasRegrasDeReserva` confere, com `InOrder`, a sequência das chamadas: período, trava, regras de reserva, gravação. Protege a **posição** da trava.
- `regraDePeriodoVioladaNaoTravaASala` confere que um pedido recusado por uma regra de período nunca chama `buscarComBloqueio`. Protege o **custo**: quem será recusado de qualquer jeito não entra na fila.

Os testes com banco continuam verdes, porque o resultado está certo: é exatamente o tipo de decisão que eles não enxergam.

**d) Rodam antes da trava as regras cuja resposta nenhum outro pedido pode mudar.**

Uma regra que depende só do pedido, do relógio e da configuração dá a mesma resposta com ou sem trava, e deve rodar antes, para não fazer ninguém esperar. Uma regra que lê o estado compartilhado (a sala, as suas reservas, as contas) precisa rodar **depois** da trava, porque é esse estado que outro pedido pode mudar entre a leitura e a gravação. É a divisão em duas interfaces do Capítulo 5, que aqui mostra para que serve.

### Pergunta 3 — Só a restrição

**a) Na maior parte das rodadas, um erro cru do banco.**

Pela tabela da Seção 8.2, só com a restrição houve zero reservas duplicadas, e em 18 de 20 rodadas o pedido derrotado recebeu um erro cru do banco, e não a recusa da RN07. Nas outras, ele chegou depois do *commit* do primeiro e foi recusado pela regra. Com a tradução do Capítulo 9, o erro cru passaria a `409` do tipo `conflito-de-horario`, mas a integridade não é o único papel da trava, como o item b mostra.

**b) Não conhece.**

A restrição sabe só de `sala_id`, do intervalo e do status da reserva. Uma disputa que ela deixa passar: Ana desativa a sala 3 enquanto Marina reserva a sala 3. Sem a trava, o pedido de Marina lê a sala ativa (RN06), a desativação de Ana confere que não há reservas pendentes (RN11) e confirma, e Marina grava a reserva. Nenhuma reserva se sobrepõe a outra, e a restrição fica quieta, com uma sala inativa e uma reunião confirmada nela. A trava protege todas as regras que leem a sala: RN06, RN13, RN07 e, quando a edição e a desativação passarem pela mesma porta no Capítulo 11, RN11 e RN14.

**c) O `'[)'` do `tstzrange`.**

`tstzrange(inicio, fim, '[)')` monta o intervalo **fechado no início e aberto no fim**. A reserva existente é `[14h, 15h)`, e a nova é `[15h, 16h)`. O instante 15h pertence só à segunda, e o operador `&&` responde que os dois intervalos não têm instante em comum.

**d) Porque as duas dizem "sobrepõe" para a mesma garantia.**

A regra responde no caminho normal, e a restrição é a rede de segurança. Se discordarem sobre o que é sobrepor, uma das duas age errado. Com a restrição fechada nos dois lados, `'[]'`, a reserva encostada passaria pela regra e seria recusada pelo banco: um pedido legítimo terminaria em erro, e a defesa viraria a causa da falha. Com a regra mais rígida que a restrição, o banco nunca seria acionado nos casos em que a regra erra para o lado da recusa, e esses erros passariam sem rede. É o preço registrado na Análise de *Trade-offs* da Seção 8.2: a RN07 escrita em dois lugares, em duas linguagens, que precisam concordar. Por isso o `EsquemaDoBancoTest` ganhou, neste capítulo, `exclusaoUsaIntervaloSemiabertoSoNasConfirmadas`, que lê a definição da restrição no catálogo e confere o `'[)'` e o filtro de status.

### Pergunta 4 — O auditório

**a) Esperam a vez; desistem só se a fila passar de 3 segundos.**

Todos os pedidos para o auditório disputam a mesma linha, e passam um de cada vez. Cada transação segura a trava por poucos milissegundos, e a fila anda rápido: no Capítulo 16, uma rajada de 150 pedidos para o mesmo horário terminou com 1 criação e 149 recusas pela RN07, com 95% das respostas abaixo de 1 segundo, sem nenhuma desistência. Os pedidos do fim da fila esperam mais, e, se a soma das esperas passar de 3 segundos, desistem com `409` do tipo `recurso-ocupado` e precisam tentar de novo. O risco cresce quando as transações ficam lentas: no "dia ruim" do Capítulo 16, com cada transação presa 5 segundos, houve desistências, e o *pool* de conexões esgotou antes, com respostas `500`. Quem espera pela trava ocupa uma conexão, e o *pool* tem 10 por instância.

**b) Cento e noventa e nove.**

Com uma versão na sala, os 200 pedidos leem a mesma versão. Um grava, e os outros 199 falham, **mesmo indo para horários diferentes**, porque a versão é da sala inteira. Se todos repetirem, a segunda rodada tem 198 falhas, a terceira 197, e assim por diante: o trabalho total cresce com o quadrado do número de pedidos, cerca de 20 mil tentativas para atender 200. Com a trava, os mesmos 200 esperam alguns milissegundos cada e são atendidos na primeira tentativa.

**c) Talvez, e só os números dirão.**

O ADR-006 manda revisitar "quando a fila de uma mesma sala se aproximar dos 3 segundos **com frequência**". Um pico de abertura, uma vez por semestre, não é frequência. Mas é o momento certo de medir: as métricas do Capítulo 16 mostram quanto tempo os pedidos esperaram e quantos desistiram. Se a abertura do auditório chegar perto do limite todas as semanas, a cláusula dispara.

**d) Não abrir para todos no mesmo minuto.**

Algumas mudanças de produto que eliminam o pico, em vez de suportá-lo:

- **inscrições com sorteio:** os pedidos são recebidos durante um período, e os horários são distribuídos depois, por sorteio ou por prioridade;
- **aberturas escalonadas:** cada departamento, ou cada dia da semana de eventos, abre em um horário diferente;
- **alocação pela organização do evento:** quem organiza distribui os horários, e as pessoas pedem a ela, e não ao sistema.

Todas trocam um problema de concorrência por uma decisão de negócio, que costuma ser mais justa do que "quem clicou primeiro".

### Próximos Passos de Evolução

- **Repetição automática para falhas transitórias.** A desistência por tempo de espera é uma recusa que convida a tentar de novo. Um cliente bem-comportado repete com espera crescente e um componente aleatório (*exponential backoff with jitter*), para não voltar todo mundo junto.
- **Filas de trabalho para picos previsíveis.** Pedidos aceitos em uma fila e processados em ordem por um consumidor eliminam a disputa por travas, ao preço de uma resposta assíncrona: o cliente recebe `202 Accepted` e consulta o resultado depois.
- ***Advisory locks*.** O PostgreSQL oferece travas por número, que não exigem uma linha para travar. Servem a disputas sobre algo que ainda não existe como linha, como "a agenda da sala 3 no dia 7", e permitem um grão mais fino que a sala inteira.
- **Observar a disputa.** Medir o tempo de espera por trava e o número de desistências por sala, para que a próxima decisão sobre concorrência seja tomada com dados. O Capítulo 16 começa esse trabalho com as métricas.
