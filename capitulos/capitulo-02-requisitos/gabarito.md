# Gabarito do Capítulo 2 — Entendendo o Problema: Requisitos, Atores e Regras de Negócio do Sistema de Reserva de Salas

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

Em todas as respostas, agora é quinta-feira, 3 de dezembro de 2026, 9h em São Paulo, e os horários estão no fuso institucional (`-03:00`).

### Pergunta 1 — Na fronteira do tempo

O método: percorrer as regras na ordem em que o sistema as aplica a uma criação. Primeiro as de período, que dependem só do intervalo e do relógio (RN03, RN04, RN05); depois as que dependem da sala (RN06, RN13, RN07). A sala 3 está ativa, e nenhum pedido informa participantes acima de 10.

| Pedido | Resultado | Justificativa |
| :--- | :--- | :--- |
| a) Seg, 07/12, 19h30 às 20h | **Aceito** (`201`) | No futuro, 30 minutos (o mínimo é inclusivo), dia útil, termina **exatamente** às 20h, o que é permitido. Dois limites atingidos no mesmo pedido, e nenhum violado. |
| a) Seg, 07/12, 7h45 às 8h30 | `422`, **RN05** | A duração de 45 minutos é válida, mas o início é anterior às 8h. Que a maior parte do intervalo caia dentro da janela não ajuda. |
| b) Ter, 08/12, 10h às 14h | **Aceito** (`201`) | Exatamente 4 horas, e o máximo é inclusivo. Dia útil, dentro da janela, sem outra reserva. |
| b) Sex, 04/12, 16h às 20h01 | `422`, **RN04** | Dura 4h01, um minuto além do máximo, e também termina depois das 20h (RN05). Ver o item d. |
| c) Seg, 07/12, 11h às 11h45 | **Aceito** (`201`) | É a reserva **encostada** na 42. Pela fórmula, `inicio_nova < fim_42` é `11:00 < 11:00`, falso, e não há conflito. Às 11h em ponto a sala está livre. |
| c) Seg, 07/12, 9h30 às 10h15 | `409`, **RN07** | Passa pelas regras de período e sobrepõe os primeiros 15 minutos da 42: `9:30 < 11:00` e `10:15 > 10:00`. O pedido é válido e colide com uma reserva que já existe. |
| c) Sex, 25/12, 10h às 11h | **Aceito** (`201`) | É Natal, mas feriados estão fora da v1 (Seção 2.1). Para a RN05, é uma sexta-feira. Uma limitação conhecida, e não um defeito. |
| c) Qui, 03/12, 8h30 às 9h30 | `422`, **RN03** | O início já passou. A metade final ainda está no futuro, mas a regra exige `inicio > agora`. Das 9h15 às 10h, seria aceito. |

**d) O `<=` e o pedido com duas violações.**

Com `<=`, muda o pedido das **11h às 11h45**: `11:00 <= 11:00` passa a ser verdadeiro, a segunda condição já era, e o pedido seria recusado com `409` por "conflitar" com uma reunião que termina quando ele começa. Ninguém conseguiria marcar duas reuniões seguidas na mesma sala. É o caso de borda que separa a implementação correta da ingênua, e por isso os intervalos são semiabertos.

O pedido de **sexta-feira, das 16h às 20h01**, viola a RN04 e a RN05. O código **não muda**: as duas são regras sobre o próprio pedido, e as duas dão `422`. O que precisa ser decidido é **qual regra informar**. As regras de período são avaliadas em ordem fixa, RN03, RN04, RN05, e a primeira violação encerra a avaliação (Capítulo 5): a resposta traz `"regra": "RN04"`. O cliente descobre uma violação por vez. Se corrigir só a duração, das 16h01 às 20h01, recebe outro `422`, agora com `RN05`. E a ordem precisa ser fixa e documentada: se variasse, o mesmo pedido devolveria ora `RN04`, ora `RN05`, e o RNF04 estaria violado.

### Pergunta 2 — Quem responde primeiro

**a) `403` para o reagendamento, com `"regra": "RN08"`; `404` para a consulta da 999.**

A reserva 57 existe, e a verificação seguinte é a propriedade: Marina é usuária comum, e a reserva é de Rafael. A RN08 recusa, e a avaliação termina ali. Que a 57 também esteja cancelada e encerrada é irrelevante para Marina, e ela nem deve ficar sabendo. A reserva 999 não existe: não há reserva para avaliar, e a resposta é `404`, sem o campo `regra`.

**b) `409 Conflict`, com `"regra": "RN09"`.**

Rafael é o dono, e a RN08 passa. A 57 é, ao mesmo tempo, **cancelada** e **encerrada** (terminou ontem às 15h). Cancelada daria `409`, e encerrada, `422`. O status é conferido antes da fase, e a resposta é `409`.

**c) `422 Unprocessable Entity`, com `"regra": "RN09"`.**

Ana é administradora, e a RN08 a deixa agir sobre qualquer reserva. Mas a RN09 vale para todos: às 9h, a reserva de Rafael, das 8h30 às 10h, está **em andamento**, e não pode ser reagendada. Mudar só o título não altera a resposta: o `PUT` age sobre a reserva inteira, e a v1 não tem uma operação separada para o título.

**d) Por que essa ordem, e como mudar de sala.**

Antes de tudo vem a autenticação: com a conta desativada, qualquer dessas operações receberia `401` (RN12), sem que o servidor procurasse a reserva. Depois:

- **Existência antes da propriedade:** não há como decidir de quem é o que não existe.
- **Propriedade antes do ciclo de vida:** por **segurança** e por **relevância**. Com a ordem invertida, Marina receberia `409` ao tentar reagendar a 57, e descobriria que uma reserva de outra pessoa foi cancelada. E, para quem não tem direito de agir, o único fato relevante é esse.
- **Status antes da fase:** por **determinismo**. Uma reserva pode ser cancelada e encerrada ao mesmo tempo, e sem precedência duas implementações razoáveis responderiam códigos diferentes. O fato mais relevante é o cancelamento, uma decisão registrada com autor e motivo (RN10), e o `409` leva o cliente a reler o estado e encontrá-la.

Para mover uma reserva da sala 3 para a 5, o reagendamento não serve: ele nunca troca a sala (RN09), e o corpo do `PUT` nem tem o campo `salaId`. Rafael compõe duas operações, **nesta ordem**:

1. **Cria a nova reserva na sala 5**, com o mesmo intervalo. Ela passa por todas as regras: a sala 5 ativa, com capacidade e livre. As duas reservas de Rafael coexistem por um instante, e a RN07 não se importa, porque compara só reservas da mesma sala.
2. **Cancela a antiga na sala 3**, com um motivo como "Transferida para a sala 5".

As duas operações não são atômicas entre si. Criando primeiro, uma recusa deixa Rafael com a reserva original. Na ordem inversa, um cancelamento seguido de uma criação recusada o deixaria sem sala, e o horário liberado na sala 3 poderia já ter outro dono. Se o cliente falhar entre os dois passos, o pior caso é Rafael ficar com duas salas, que um cancelamento corrige. A regra geral: **entre duas ordens possíveis, escolha aquela cuja falha no meio deixa o sistema em um estado seguro**.

### Pergunta 3 — A reforma da sala 3

**a) Para 8: aceita (`200`). Para 6: `409`, com `"regra": "RN14"`.**

As reservas que ainda não terminaram têm 6 e 8 participantes, e o limite é inclusivo: oito pessoas cabem em uma sala de 8. Com 6, a reunião de Marina deixaria de caber.

Não é `422` porque o obstáculo é de outra natureza. Na RN13, o **próprio pedido** viola a regra: 11 pessoas em uma sala de 10 é inaceitável em qualquer estado do sistema. Na RN14, o pedido é válido em si: uma sala de capacidade 6 é perfeitamente possível. O que impede a redução é o **estado atual**, a reserva de Marina. O pedido seria aceito em outro momento, se a reserva fosse cancelada ou reagendada com menos gente, e a reação esperada é reler o estado e decidir de novo: a definição do `409`.

**b) `409 Conflict`, com `"regra": "RN11"`.**

A sala tem duas reservas pendentes, e a de Rafael **conta**, mesmo já tendo começado: uma reserva em andamento tem `fim > agora`, e a sala está ocupada neste momento. Ana tem dois caminhos:

- **cancelar as duas e desativar em seguida**, cada cancelamento com um motivo, como "Sala 3 interditada para reforma", e Ana registrada como autora (RN10). O cancelamento antecipado da reunião em curso é permitido;
- **esperar o fim da reunião de Rafael**, às 10h, cancelar só a de Marina e desativar. É o caminho menos disruptivo.

Entre o último cancelamento e a desativação, alguém pode criar uma reserva nova na sala, que ainda está ativa. A desativação volta a receber `409`, e Ana repete. Com a RN11 protegida contra corridas (Capítulo 11), o sistema **nunca** termina com uma sala inativa e uma reunião por acontecer nela, ainda que o caminho exija mais de uma tentativa.

**c) Nem uma coisa nem outra.**

- **Reagendar trocando a sala?** Não. O reagendamento nunca troca a sala, e ser administradora não muda isso.
- **Criar a reserva "em nome de Marina"?** Também não. O dono de uma reserva é quem está autenticado na criação (Seção 2.2). Se Ana criasse a reserva na sala 5, a dona seria **Ana**: a reserva não apareceria na lista de Marina, Marina não poderia detalhá-la, reagendá-la nem cancelá-la (RN08), e o registro diria que foi Ana quem reservou.

O caminho que respeita as regras é a composição da Pergunta 2 com dois atores. Ana avisa Marina por fora do sistema, porque a v1 não envia notificações. **Marina cria** a nova reserva na sala 5. A reserva antiga é **cancelada**, por Marina ou por Ana, com um motivo como "Transferida para a sala 5: reforma da sala 3". Sem reservas pendentes, Ana **desativa** a sala. Cada passo deixa um rastro coerente: quem reservou a sala 5 é quem vai usá-la, e quem cancelou assumiu o cancelamento com nome e motivo.

**d) Ganha-se um passo; perde-se a decisão consciente e a reversibilidade.**

O ganho é real: uma operação em vez de várias, e nenhuma corrida entre o último cancelamento e a desativação, porque as duas coisas aconteceriam juntas.

O que enfraquece é a garantia que motivou a RN11, a terceira dor de Ana: **nenhuma decisão administrativa atropela reservas confirmadas sem que alguém assuma, com nome e justificativa, cada cancelamento**. Com o cancelamento automático, um clique em "desativar" apagaria vinte reuniões com um motivo genérico, e ninguém teria olhado para elas uma a uma. Dois agravantes tornam a troca pior do que parece:

- **A operação deixa de ser reversível.** Desativar uma sala se desfaz reativando-a; um cancelamento é definitivo (Seção 2.3). Desativar a sala errada por engano passaria a custar vinte reuniões, que reativar a sala não devolve.
- **A v1 não tem notificações** (Seção 2.1). Ninguém seria avisado: Marina descobriria o cancelamento na porta da sala, que é exatamente a "descoberta na véspera" de que Ana se queixava, agora do lado de quem reservou.

A RN11 troca a conveniência por uma recusa **no momento da decisão**, com a lista do que precisa ser resolvido. Quando houver notificações, o cancelamento em lote pode voltar à mesa, como operação explícita e confirmada, e não como efeito colateral.

### Pergunta 4 — Os dois administradores

**a) A intercalação, e por que a autodesativação não ajuda.**

| Instante | Ana desativa Bruno | Bruno desativa Ana |
| :---: | :--- | :--- |
| t1 | O alvo não sou eu; Bruno existe; administradores ativos: 2. Ok. | |
| t2 | | O alvo não sou eu; Ana existe; administradores ativos: 2. Ok. |
| t3 | Grava: Bruno inativo. | |
| t4 | | Grava: Ana inativa. |

Nenhum administrador ativo, e sem conserto pela API: só administradores reativam contas, e não há rota de promoção. Resta intervir à mão no banco.

A proibição de autodesativação garante um administrador ativo só em uma execução **sequencial**, em que o autor do pedido continua ativo no fim. Aqui, nenhum dos dois desativa a si mesmo: cada um é o alvo do outro. A RN12 também não ajuda: ela confere a conta no **início** da requisição, e a de Bruno já tinha passado por ali quando a desativação dele foi gravada.

**b) *Write skew*.**

A estrutura é a mesma do *double booking*: duas operações **leem o mesmo conjunto** (os administradores ativos; as reservas da sala no intervalo), **conferem uma condição** sobre ele ("restará um administrador"; "não há sobreposição") e **gravam coisas diferentes** (contas diferentes; reservas diferentes) que, somadas, violam a condição que cada uma conferiu.

Não é uma atualização perdida porque ninguém sobrescreve ninguém. Na atualização perdida, duas operações alteram **o mesmo item**, e um efeito desaparece: é o risco do reagendamento e do cancelamento simultâneos da mesma reserva. No *write skew*, as duas gravações sobrevivem, e é a sobrevivência das duas que viola a regra. Olhando cada gravação sozinha, nada parece errado.

**c) Nenhuma das duas resolve.**

Conferir de novo **encurta a janela, e não a fecha**: entre a segunda conferência e a gravação ainda cabe a outra requisição. Qualquer número de conferências extras deixa o mesmo problema, porque conferir e gravar continuam sendo passos separados.

A trava na memória do servidor falha porque o sistema pode rodar em várias instâncias (Capítulo 1): as requisições de Ana e de Bruno podem cair em instâncias diferentes, cada uma com a sua trava, e nunca esperariam uma pela outra.

O que resolve é tornar conferência e gravação **indivisíveis em relação às outras operações sobre o mesmo conjunto**, com um ponto de espera **único para todas as instâncias**. No livro, esse ponto é o banco: no Capítulo 13, a desativação trava os administradores ativos, sempre na mesma ordem, **antes** de contá-los. A requisição de Bruno espera a de Ana; quando conta, encontra só Ana, que é o alvo, e recebe `422` (RN15). O sistema termina com Ana ativa e Bruno inativo, um estado legítimo, que Ana desfaz reativando Bruno se tudo foi um mal-entendido.

**d) A janela aceita.**

**Como acontece:** a desativação confere se Carlos tem reservas pendentes, não encontra nenhuma e grava. Ao mesmo tempo, a criação de Carlos já passou pela autenticação, com a conta ainda ativa, e segue: trava a **sala**, aplica as regras e grava. As duas operações não disputam nenhum recurso em comum, porque a criação protege a sala, e não o usuário. Se a reserva é gravada depois da conferência, ela escapa: um usuário inativo dono de uma reserva futura, a reserva órfã que a RN15 queria evitar.

**Por que o livro aceita:** o dano é pequeno e recuperável. Nenhuma regra da agenda é violada, e o administrador encontra a reserva na listagem geral e a cancela com um motivo. Fechar a janela custaria travar também o usuário em **toda** criação de reserva, a operação mais usada do sistema, para proteger uma coincidência de milissegundos. É o que a Seção 2.6 chamou de especificação madura: dizer o que protege, o que não protege e por quê.

**O que impede Carlos de continuar:** a **RN12**. Gravada a desativação, toda requisição dele recebe `401`, mesmo com um *token* de assinatura válida, porque a conta é consultada a cada requisição. O *login* também é recusado. A janela permite, no máximo, a reserva que já estava a caminho.

### Próximos Passos de Evolução

- **Feriados e calendário institucional.** Um cadastro de datas consultado pela janela de funcionamento resolveria o Natal. A pergunta difícil é de negócio: o que fazer com as reservas já confirmadas para uma data declarada feriado depois? A resposta provavelmente seguiria a RN11 e a RN14: recusar a declaração enquanto houver reservas pendentes.
- **Um fuso horário por sala.** Para unidades em fusos diferentes, o fuso passaria a ser atributo da sala ou do prédio. A RN05 deixaria de ser uma regra de período pura, porque passaria a depender da sala, e a consulta de disponibilidade teria de aplicá-la sala por sala.
- **Trilha completa de auditoria.** Registrar cada versão de cada reserva, com quem mudou o quê e os valores anteriores, em tabelas de histórico ou em um registro de eventos. No extremo, a ideia leva ao *event sourcing*, em que o estado atual é derivado da sequência de eventos.
- **Anonimização para a LGPD.** Atender a pedidos de eliminação de dados pessoais em um sistema que nunca apaga, trocando nome e e-mail de contas desativadas por pseudônimos e preservando as reservas.
- **Reservas recorrentes.** Uma série ("toda terça às 10h") exige decidir o que acontece quando uma ocorrência conflita, como cancelar uma ocorrência sem afetar a série, e como proteger a criação de muitas reservas de uma vez contra corridas.
