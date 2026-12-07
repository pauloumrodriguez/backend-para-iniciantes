# Gabarito do Capítulo 2 — Entendendo o Problema: Requisitos, Atores e Regras de Negócio do Sistema de Reserva de Salas

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

Em todas as respostas, agora é quinta-feira, 3 de dezembro de 2026, 9h em São Paulo, e os horários estão no fuso institucional (`-03:00`).

### Pergunta 1 — Na fronteira do tempo

Antes de olhar caso a caso, vale fixar o método. Para cada pedido, percorremos as regras na ordem em que o sistema as aplica a uma criação de reserva: primeiro as **regras de período**, que dependem apenas do intervalo e do relógio (RN03, RN04 e RN05, nessa ordem), e depois as **regras de reserva**, que dependem da sala (RN06, RN13 e, por último, RN07). A sala 3 está ativa (RN06) e nenhum pedido informa o número de participantes, então consideramos que todos respeitam a capacidade de 10 (RN13).

| Pedido                       | Resultado                       | Justificativa                                                                                                                                                                                                                                                                                          |
| :--------------------------- | :------------------------------ | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| a) Seg, 07/12, 19h30 às 20h  | **Aceito** (`201`)              | Está no futuro (RN03). Dura exatamente 30 minutos, e o limite inferior é inclusivo (RN04). É dia útil, começa depois das 8h e termina **exatamente** às 20h, o que é permitido (RN05). Não há outra reserva nesse horário (RN07). Dois limites inclusivos atingidos no mesmo pedido, e nenhum violado. |
| b) Seg, 07/12, 7h45 às 8h30  | `422`, **RN05**                 | A duração de 45 minutos é válida, mas o início é anterior às 8h. O fato de a maior parte do intervalo cair dentro da janela não ajuda: a regra exige `inicio >= 08:00`.                                                                                                                                |
| c) Sex, 04/12, 16h às 20h01  | `422`, **RN04** (e também RN05) | O pedido dura 4h01, um minuto além do máximo (RN04), e termina depois das 20h (RN05). Duas regras violadas; a discussão está ao final da resposta.                                                                                                                                                     |
| d) Ter, 08/12, 10h às 14h    | **Aceito** (`201`)              | Dura exatamente 4 horas, e o limite superior é inclusivo (RN04). Terça-feira, dentro da janela, sem outra reserva no dia.                                                                                                                                                                              |
| e) Seg, 07/12, 11h às 11h45  | **Aceito** (`201`)              | É a reserva **encostada** na reserva 42. Pela fórmula da RN07: `inicio_nova < fim_42` vira `11:00 < 11:00`, que é falso; como as duas condições precisam ser verdadeiras, não há conflito. Às 11h em ponto, a sala já está livre.                                                                      |
| f) Seg, 07/12, 9h30 às 10h15 | `409`, **RN07**                 | Passa por todas as regras de período (45 minutos, dentro da janela, no futuro), mas sobrepõe os primeiros 15 minutos da reserva 42: `9:30 < 11:00` e `10:15 > 10:00`, ambas verdadeiras. O pedido em si é válido; ele colide com uma reserva que já existe.                                            |
| g) Sex, 25/12, 10h às 11h    | **Aceito** (`201`)              | É Natal, mas feriados estão fora do escopo da v1 (Seção 2.1). Para a RN05, 25 de dezembro de 2026 é apenas uma sexta-feira. Não é um defeito, e sim uma **limitação conhecida e documentada**.                                                                                                         |
| h) Qui, 03/12, 8h30 às 9h30  | `422`, **RN03**                 | O início (8h30) já passou. A metade final do intervalo, das 9h às 9h30, ainda está no futuro, mas a regra exige `inicio > agora`. Quem precisa da sala agora deve pedir um intervalo que comece depois das 9h, como das 9h15 às 10h.                                                                   |

**Em qual pedido a resposta mudaria se a fórmula usasse `<=` no lugar de `<`?**

No pedido **(e)**. Com `inicio_nova <= fim_existente`, a primeira condição passaria a ser `11:00 <= 11:00`, verdadeira; a segunda (`11:45 > 10:00`) já era verdadeira; o pedido seria recusado com `409` por "conflitar" com uma reunião que termina exatamente quando ele começa. O mesmo aconteceria, do outro lado, com um pedido que terminasse às 10h em ponto, se a segunda condição usasse `>=`. Nenhum dos oito pedidos termina às 10h, por isso só o (e) é afetado.

O erro parece pequeno, mas tem um efeito enorme no uso real: ninguém conseguiria marcar duas reuniões seguidas na mesma sala, e as equipes passariam a deixar intervalos artificiais entre reservas. É por isso que a RN07 usa intervalos **semiabertos** `[inicio, fim)`, e por isso os testes do Capítulo 12 verificam exatamente esse caso de borda.

**Em qual pedido mais de uma regra é violada, e o código de status muda por isso?**

No pedido **(c)**, que viola a RN04 e a RN05. O código de status **não muda**: as duas são regras de negócio sobre o próprio pedido, e ambas produzem `422`. O que a resposta precisa decidir é **qual regra informar** no campo `regra`. O livro avalia as regras de período em uma ordem fixa (RN03, RN04, RN05) e interrompe a avaliação na **primeira violação** (Capítulos 5 e 10). A resposta traz, portanto, `"regra": "RN04"`.

Duas consequências práticas. Primeiro, o cliente descobre uma violação por vez: se corrigir apenas a duração, mantendo o fim às 20h01 (por exemplo, das 16h01 às 20h01), receberá um novo `422`, agora com `"regra": "RN05"`. Segundo, a ordem precisa ser **fixa e documentada**: se ela variasse de uma execução para outra, o mesmo pedido poderia devolver ora `RN04`, ora `RN05`, e o RNF04 (previsibilidade de erros) estaria violado. Um pedido das 16h às 20h, aliás, passaria pelas duas regras: dura exatamente 4 horas e termina exatamente às 20h.

### Pergunta 2 — Quem responde primeiro

**a) Marina reagenda a reserva 57: `403 Forbidden` (RN08).**

A reserva 57 existe, então a verificação de existência passa. Em seguida vem a propriedade: Marina tem papel `ROLE_USER`, e a reserva pertence a Rafael. A RN08 recusa a operação, e a avaliação termina aí. Que a reserva 57 também esteja cancelada (o que levaria a `409`) e encerrada é irrelevante para Marina, e, como veremos na justificativa da ordem, ela nem deve ficar sabendo disso.

**b) Rafael cancela a reserva 57: `409 Conflict` (RN09).**

Rafael é o dono, então a RN08 passa. A reserva 57 é, ao mesmo tempo, **cancelada** (desde terça-feira) e **encerrada** (terminou na quarta-feira às 15h, antes de agora). As duas situações levariam a respostas diferentes: `409` para a cancelada e `422` para a encerrada. A regra de precedência resolve o impasse: o **status é verificado antes da fase**, e a resposta é `409`, com `"regra": "RN09"`.

**c) Ana corrige o título da reserva em andamento: `422 Unprocessable Entity` (RN09).**

Ana é administradora, e a RN08 permite que ela atue sobre qualquer reserva. Mas a RN09 vale para todos, inclusive para administradores: às 9h, a reserva de Rafael (das 8h30 às 10h) está **em andamento**, e uma reserva em andamento não pode ser reagendada. O fato de a mudança ser apenas no título não altera a resposta. O reagendamento (`PUT`) é uma operação sobre a reserva como um todo, e não sobre campos isolados. A v1 não oferece uma operação separada para editar o título.

**d) Marina consulta a reserva 999: `404 Not Found`.**

Não há reserva para avaliar. Nenhuma das regras seguintes (propriedade, ciclo de vida) tem sobre o que operar.

**Por que essa ordem: existência, propriedade, status, fase?**

Antes de todas elas, vale lembrar, vem a autenticação: se a conta de Marina estivesse desativada, todas as quatro operações receberiam `401` (RN12), sem que o servidor sequer procurasse a reserva. Depois disso:

- **Existência antes da propriedade:** não há como decidir de quem é algo que não existe. A propriedade é uma comparação entre o dono da reserva e o usuário autenticado; sem reserva, não há dono a comparar.
- **Propriedade antes do ciclo de vida:** por **segurança** e por **relevância**. Se o ciclo de vida fosse verificado primeiro, Marina receberia `409` ao tentar reagendar a reserva 57, e descobriria que uma reserva de outra pessoa foi cancelada, uma informação que não lhe pertence. Além disso, para quem não tem direito de agir, o único fato relevante é justamente esse: não tem direito. Qualquer outro motivo de recusa seria ruído.
- **Status antes da fase:** por **determinismo** e por **lógica de negócio**. Uma reserva pode ser cancelada e encerrada ao mesmo tempo; sem uma precedência definida, duas implementações razoáveis responderiam códigos diferentes para a mesma situação, violando o RNF04. E o fato mais relevante sobre a reserva 57 é ter sido cancelada, uma decisão registrada por alguém (RN10), e não o fato derivado de que ela também já teria terminado. O `409` orienta o cliente a reler o estado, onde encontrará o cancelamento com seu motivo.

**Como Rafael move uma reserva futura da sala 3 para a sala 5?**

O reagendamento não serve: ele nunca troca a sala (RN09), e o próprio contrato do `PUT` não tem o campo `salaId`. O caminho é compor duas operações, **nesta ordem**:

1. **Criar a nova reserva na sala 5** (`POST /api/v1/reservas`, com o mesmo intervalo e o mesmo número de participantes). Ela passa por todas as regras: a sala 5 precisa estar ativa (RN06), comportar os participantes (RN13) e estar livre no intervalo (RN07). As duas reservas de Rafael podem coexistir por alguns instantes, porque estão em salas diferentes, e a RN07 só compara reservas da mesma sala.
2. **Cancelar a reserva antiga na sala 3** (`PATCH /api/v1/reservas/{id}/cancelamento`), com um motivo como "Transferida para a sala 5".

A ordem importa porque as duas operações **não são atômicas** entre si. Criando primeiro, se a nova reserva for recusada (a sala 5 está ocupada, por exemplo), Rafael continua com a reserva original. Na ordem inversa, um cancelamento seguido de uma criação recusada deixaria Rafael sem sala nenhuma, e o horário liberado na sala 3 poderia já ter sido ocupado por outra pessoa. Se o cliente falhar entre os dois passos, o pior resultado na ordem correta é Rafael ficar temporariamente com duas salas, um estado fácil de corrigir com um cancelamento. É uma regra geral de composição: **entre duas ordens possíveis, prefira aquela cuja falha no meio do caminho deixa o sistema em um estado seguro**.

### Pergunta 3 — A reforma da sala 3

Estado de partida: a sala 3 tem capacidade 10 e duas reservas confirmadas que ainda não terminaram (`fim > agora`): a de Rafael, em andamento até as 10h, com 6 participantes, e a de Marina, na próxima terça-feira, com 8.

**a) Redução de capacidade para 8 e para 6.**

- **Para 8: aceita** (`200`). A RN14 exige que a nova capacidade não seja menor que o número de participantes de nenhuma reserva confirmada pendente. As duas reservas pendentes têm 6 e 8 participantes, e o limite é inclusivo: uma reunião de 8 pessoas cabe em uma sala de 8.
- **Para 6: recusada com `409 Conflict`** (RN14). A reserva de Marina, com 8 participantes, deixaria de caber. A de Rafael, com 6, não seria problema. Reservas encerradas ou canceladas, por maiores que tenham sido, não entram na conta.

**Por que `409`, e não `422` como na RN13?** Porque o obstáculo tem outra natureza. Na RN13, o **próprio pedido** viola a regra: uma reserva de 11 pessoas em uma sala de 10 é inaceitável em qualquer estado do sistema, e insistir nela falhará sempre (`422`). Na RN14, o pedido **por si só é válido**: uma sala com capacidade 6 é perfeitamente possível, e Ana poderia cadastrar outra sala assim sem nenhum problema. O que impede a redução é a sua **incompatibilidade com o estado atual**, a reserva de Marina, que já existe. É a definição de `409` do Capítulo 1: o pedido seria aceitável em outro momento (bastaria a reserva de Marina ser cancelada ou reagendada com menos participantes), e a reação esperada do cliente é reler o estado e decidir de novo.

**b) Desativação da sala às 9h: `409 Conflict` (RN11).**

A sala 3 tem duas reservas pendentes, e a de Rafael **conta**, mesmo já tendo começado: uma reserva em andamento ainda tem `fim > agora`, e a sala está literalmente ocupada neste momento. A RN11 recusa a desativação.

Ana tem dois caminhos:

- **Cancelar as duas reservas e desativar em seguida.** O cancelamento antecipado da reserva de Rafael é permitido pela RN09; o da reserva de Marina também, por ser futura. Cada cancelamento exige um motivo (por exemplo, "Sala 3 interditada para reforma") e registra Ana como autora (RN10).
- **Esperar o término da reunião de Rafael** às 10h, cancelar apenas a reserva de Marina e então desativar. É o caminho menos disruptivo: a reunião em curso não é interrompida, e a reforma provavelmente não começa no meio dela.

Um detalhe sob concorrência: entre o último cancelamento e a desativação, alguém pode criar uma nova reserva na sala 3, que ainda está ativa. Nesse caso, a desativação volta a receber `409`, e Ana precisa repetir o processo. A RN11, protegida contra corridas (Capítulo 11), garante que o sistema **nunca** termine com uma sala inativa e uma reunião confirmada ainda por acontecer nela, ainda que o caminho até a desativação exija mais de uma tentativa.

**c) Transferir a reunião de Marina para a sala 5.**

- **Reagendar trocando a sala?** Não. O reagendamento nunca troca a sala (RN09), e o contrato do `PUT` nem tem o campo `salaId`. Ser administradora não muda isso.
- **Ana criar a nova reserva "em nome de Marina"?** Também não. Ninguém cria reservas para outra pessoa, nem o administrador (Seção 2.2): o dono de uma reserva é sempre o usuário autenticado no momento da criação. Se Ana criasse a reserva na sala 5, **Ana** seria a dona. A reserva não apareceria na lista de Marina (`GET /api/v1/reservas/minhas`), e Marina não poderia detalhá-la, reagendá-la nem cancelá-la (RN08). O registro diria, além disso, que foi Ana quem reservou a sala, o que não é verdade do ponto de vista do negócio.

O caminho que respeita as regras repete a composição da Pergunta 2, agora com dois atores:

1. Ana avisa Marina da reforma, por fora do sistema, já que a v1 não envia notificações (Seção 2.1).
2. **Marina cria** a nova reserva na sala 5, com o mesmo intervalo e os 8 participantes. A sala 5 precisa estar ativa, comportar 8 pessoas e estar livre.
3. A reserva antiga na sala 3 é **cancelada**, por Marina ou por Ana, com um motivo como "Transferida para a sala 5: sala 3 em reforma".
4. Sem reservas pendentes (e depois do término da reunião de Rafael, ou do seu cancelamento), Ana **desativa** a sala 3.

Repare que o sistema não oferece um atalho para essa operação, e isso é uma escolha. Cada passo deixa um rastro coerente: quem reservou a sala 5 é quem vai usá-la, e quem cancelou a reserva da sala 3 assumiu esse cancelamento com nome e motivo.

### Pergunta 4 — Os dois administradores

**a) A intercalação que deixa o sistema sem administrador.**

Cada requisição aplica a RN15 de forma ingênua, verificando e depois gravando:

| Instante | Ana desativa Bruno                                                                                                                         | Bruno desativa Ana                                                                                                     |
| :------: | :----------------------------------------------------------------------------------------------------------------------------------------- | :--------------------------------------------------------------------------------------------------------------------- |
|    t1    | O alvo não sou eu; Bruno existe; administradores ativos: 2 (Ana e Bruno), logo Bruno não é o último; Bruno não tem reservas pendentes. Ok. |                                                                                                                        |
|    t2    |                                                                                                                                            | O alvo não sou eu; Ana existe; administradores ativos: 2, logo Ana não é a última; Ana não tem reservas pendentes. Ok. |
|    t3    | Grava: Bruno inativo.                                                                                                                      |                                                                                                                        |
|    t4    |                                                                                                                                            | Grava: Ana inativa.                                                                                                    |

Resultado: nenhum administrador ativo. Como a API não tem rota de promoção e só administradores reativam contas, o sistema fica **sem conserto pela API**: a única saída é uma intervenção manual no banco de dados.

A **proibição de autodesativação não impede** o desfecho porque nenhum dos dois está desativando a si mesmo: cada um é o alvo da requisição do outro. Essa proibição garante a existência de pelo menos um administrador apenas em uma execução **sequencial**, porque nela o autor da requisição continua ativo ao final. Sob concorrência, o autor de uma requisição pode ser desativado pela outra, e a garantia desaparece.

Note também que a RN12 não ajuda: ela verifica a conta no **início** de cada requisição. Quando a desativação de Ana chega ao banco, a requisição de Bruno já passou pela autenticação e segue normalmente.

**b) O nome da anomalia: _write skew_.**

O que ela tem em comum com o _double booking_ da RN07 é a estrutura em três passos:

1. **Duas operações leem o mesmo conjunto de dados.** Aqui, o conjunto dos administradores ativos; no _double booking_, as reservas confirmadas da sala no intervalo pedido.
2. **Cada uma verifica uma condição sobre esse conjunto.** "Restará pelo menos um administrador"; "não há sobreposição".
3. **Cada uma grava algo diferente.** Aqui, contas diferentes; lá, reservas diferentes. Combinadas, essas gravações violam a condição que cada operação verificou e considerou satisfeita.

**Não é uma atualização perdida.** Em uma atualização perdida, duas operações alteram **o mesmo item**, e a última gravação sobrescreve a primeira: um efeito desaparece. É o risco do reagendamento e do cancelamento simultâneos da mesma reserva (RN09). No _write skew_, nenhuma gravação sobrescreve a outra, porque cada uma altera um item diferente. As duas sobrevivem, e é justamente a sobrevivência das duas que viola a regra. Por isso o _write skew_ é mais traiçoeiro: olhando cada gravação isoladamente, nada parece errado.

**c) "Verificar de novo antes de gravar" resolve? E uma trava na memória do servidor?**

**Verificar de novo não resolve.** A segunda verificação apenas encurta a janela entre ler e gravar, mas não a elimina: entre a nova verificação e a gravação ainda há tempo para a outra requisição agir. Qualquer número de verificações extras deixa o mesmo problema, porque verificar e gravar continuam sendo passos separados. É a essência do padrão **verificar-e-agir** (_check-then-act_): o defeito não está em verificar mal, e sim em agir com base em uma leitura que pode ter envelhecido.

**Uma trava na memória do servidor também não resolve.** O sistema pode rodar em várias instâncias (Capítulo 1), e as requisições de Ana e de Bruno podem ser atendidas por instâncias diferentes, cada uma com sua própria memória e, portanto, sua própria trava. Elas nunca esperariam uma pela outra. A trava também desapareceria a cada reinício da instância.

O que resolve é tornar a verificação e a gravação **indivisíveis em relação às outras operações sobre o mesmo conjunto**: a segunda requisição precisa esperar a primeira terminar e só então contar os administradores. O ponto de espera precisa ser compartilhado por todas as instâncias, e esse ponto é o banco de dados. No Capítulo 11, a desativação de um usuário trava os administradores ativos, sempre em ordem crescente de `id`, **antes** de contá-los. Com isso, a requisição de Bruno espera a de Ana terminar. Quando volta a contar, encontra apenas um administrador ativo, a própria Ana, que é justamente o alvo, e recebe `422` (RN15). O sistema termina com Ana ativa e Bruno inativo, um estado legítimo, que Ana pode desfazer reativando Bruno se tudo tiver sido um mal-entendido.

**d) A janela residual de Carlos.**

**Como acontece:** a desativação de Carlos verifica se ele tem reservas pendentes e, não encontrando nenhuma, grava a desativação. Ao mesmo tempo, a requisição de Carlos para criar uma reserva já passou pela autenticação (sua conta ainda estava ativa) e segue seu fluxo: trava a **sala**, aplica as regras e grava a reserva. As duas operações não disputam nenhum recurso em comum, porque a criação de reservas protege a sala, mas não o usuário. Se a reserva de Carlos for gravada depois que a desativação fez sua verificação, ela escapa: o sistema termina com um usuário inativo dono de uma reserva futura, exatamente a "reserva órfã" que a RN15 queria evitar.

**Por que o livro aceita essa janela:** é uma decisão de custo e benefício.

- **O dano é benigno e recuperável.** Nenhuma regra de integridade da agenda é violada (a RN07, por exemplo, continua garantida), e o administrador pode localizar a reserva na listagem geral (`GET /api/v1/reservas`, cuja representação traz o `usuarioId`) e cancelá-la com um motivo.
- **Fechar a janela custaria caro.** Seria preciso travar também o usuário em toda criação de reserva, o fluxo mais frequente do sistema. Todas as criações passariam a pagar um custo extra, e a ordem global de travamentos ficaria mais complexa (usuário e sala na mesma transação), para proteger um evento raro, que depende de uma coincidência de milissegundos entre a desativação e uma criação feita pelo próprio usuário.

É um exemplo do que a Seção 2.6 chamou de especificação madura: em vez de prometer proteção total, ela diz o que protege, o que não protege e por quê.

**O que impede Carlos de continuar:** a **RN12**. A partir do momento em que a desativação é gravada, toda nova requisição de Carlos recebe `401 Unauthorized`, com o cabeçalho `WWW-Authenticate: Bearer`, mesmo que seu token tenha assinatura válida e ainda não tenha expirado, porque o servidor consulta o estado da conta a cada requisição. Um novo _login_ também recebe `401`. A janela residual permite, no máximo, a reserva que já estava em andamento no momento da desativação.

### Próximos Passos de Evolução

- **Feriados e calendário institucional.** Um cadastro de datas especiais consultado pela janela de funcionamento resolveria o caso do Natal. A pergunta difícil não é técnica, e sim de negócio: o que fazer com as reservas já confirmadas para uma data declarada feriado depois de criadas? A resposta provavelmente seguiria o padrão da RN11 e da RN14: recusar a declaração enquanto houver reservas pendentes, ou exigir o cancelamento explícito, com motivo, de cada uma.
- **Um fuso horário por sala.** Para instituições com unidades em fusos diferentes, o fuso deixaria de ser uma configuração da instalação e passaria a ser um atributo da sala (ou do prédio). A consequência arquitetural é sutil: a RN05 passaria a depender da sala e deixaria de ser uma regra de período pura, o que mudaria a forma como a consulta de disponibilidade a aplica, sala por sala.
- **Trilha completa de auditoria.** Registrar cada versão de cada reserva, com quem alterou o quê e os valores anteriores, por meio de tabelas de histórico ou de um registro de eventos. Levada ao extremo, a ideia leva ao _event sourcing_, em que o estado atual é derivado da sequência completa de eventos, uma arquitetura poderosa e bem mais complexa que a do livro.
- **Anonimização para a LGPD.** Atender a pedidos de eliminação de dados pessoais em um sistema que nunca apaga: substituir nome e e-mail de usuários desativados por pseudônimos, preservando as reservas e as estatísticas de uso das salas.
- **Reservas recorrentes.** Uma série ("toda terça às 10h") exige decidir o que acontece quando uma das ocorrências conflita (recusar a série inteira ou criar as demais), como cancelar uma única ocorrência sem afetar a série, e como proteger a criação de muitas reservas de uma vez contra corridas.
