# Gabarito do Capítulo 12 — Disponibilidade e Agenda

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

### Pergunta 1 — A consulta sem regras

**a) "As cinco estão livres", seguido de uma recusa.**

Às 3h de um domingo, nenhuma sala tem reserva, e a consulta sem regras devolveria as cinco salas ativas. O pedido de reserva para qualquer uma delas, logo em seguida, receberia `422 fora-do-horario-de-funcionamento`, pela RN05 (ou `422` pela RN03, se aquele domingo já tivesse passado). A consulta existe para antecipar a resposta da criação. Sem as regras, ela anuncia como livre o que o sistema nunca aceitaria, e o cliente aprende a desconfiar dela.

**b) A divisão das regras em duas interfaces.**

No Capítulo 5, as regras foram separadas em `RegraValidacaoPeriodo`, que só precisa de dois instantes, e `RegraValidacaoReserva`, que precisa da sala e do pedido. A consulta tem apenas o intervalo, e é exatamente o que a primeira interface pede. Com uma interface única, a consulta teria de fabricar uma reserva falsa, com sala e participantes inventados, só para poder perguntar.

**c) Em nenhum. Muda uma linha de configuração.**

A janela vem do `ReservasProperties` do Capítulo 6, com `20:00` como padrão no próprio `record`. Basta `reservas.funcionamento.fechamento: "21:00"` no `application.yml`, ou a variável de ambiente `RESERVAS_FUNCIONAMENTO_FECHAMENTO=21:00`. A consulta e a criação continuam de acordo porque recebem do Spring **a mesma lista** de regras de período, e a mesma regra lê a mesma propriedade. O único texto que envelhece é o comentário da Seção 12.3 sobre o teto da agenda: com treze horas de janela, são no máximo vinte e seis reservas por sala em um dia.

**d) A agenda, e a regra continua inteira.**

`GET /api/v1/salas/{id}/reservas?data=...` responde "o que há nesta sala neste dia", sem aplicar as regras de período. Uma lista vazia significa "livre o dia inteiro". Para saber isso de todas as salas, são cinco chamadas, uma por sala, ou uma rota nova, se a pergunta ficar frequente.

Afrouxar a RN04 só na consulta faria a consulta responder sobre intervalos que a criação recusa, o desacordo do item a. Afrouxá-la de vez seria pior: o limite de quatro horas existe para que uma pessoa não ocupe uma sala o dia inteiro, e mudaria uma regra de negócio para servir a uma pergunta que não é um pedido de reserva. É a Análise de Trade-offs da Seção 12.2: perguntas legítimas que não são pedidos de reserva pertencem a outra rota.

### Pergunta 2 — O cliente de Paris

**a) Onde o *offset* viaja.**

Na criação, os instantes vão no **corpo JSON**, onde `+` é só um caractere. Na consulta, eles vão na **URL**, em parâmetros de consulta, onde `+` é a forma antiga de escrever um espaço. A equipe de Paris escreve `+01:00`; quem usa `-03:00` nunca encontra o problema.

**b) `2026-12-07T14:00:00 01:00`.**

O `+` chega como espaço, e o texto deixa de ser um instante ISO-8601. O `@DateTimeFormat` não consegue converter o valor, e o tratador central do Capítulo 9 responde `400 requisicao-invalida`, com a mensagem que pede um instante com *offset*.

**c) O servidor estaria consertando o pedido de outro sistema.**

- **A URL do cliente está errada**, pelas regras de codificação de URLs. Corrigir no servidor esconde o defeito, e o mesmo cliente vai falhar com o próximo serviço que conversar com ele.
- **O servidor passaria a adivinhar.** Um espaço pode ter sido um espaço. A troca vale para este parâmetro, mas um filtro genérico corromperia qualquer texto que tivesse espaços de verdade.
- **O contrato passaria a aceitar uma forma inválida**, que precisaria ser documentada, testada e mantida para sempre, porque algum cliente vai depender dela.
- **A entrada estrita do Capítulo 9** tem o motivo oposto: recusar com clareza o que não pôde ser lido, em vez de interpretar.

**d) Deixar a biblioteca codificar os parâmetros.**

As bibliotecas de HTTP codificam os valores quando eles são passados **como parâmetros**, e não colados no texto da URL. Codificado, o sinal viaja como `%2B`, e a resposta é `200`. Uma alternativa que contorna o problema é enviar os instantes em UTC, com `Z` (`2026-12-07T13:00:00Z`): o *offset* continua explícito, como o ADR-007 exige, e não há `+`. Em qualquer caso, a integração deve ter um teste com *offset* positivo.

### Pergunta 3 — A sala que sumiu

**a) Não. Ela descreveu um momento que já passou.**

A consulta promete o estado do banco no instante da leitura, sob as mesmas regras da criação: uma fotografia, e não uma reserva. Nos dois minutos que Marina levou para decidir, outra pessoa reservou a Peroba. Quem garante a RN07 é o `POST`, sob a trava do Capítulo 8, e o `409` mostra que essa garantia funcionou.

**b) Porque a trava não sobreviveria e custaria caro.**

A trava de uma linha dura enquanto a transação estiver aberta, e a transação de uma consulta termina com a resposta. Uma trava que atravessasse dois pedidos HTTP exigiria um estado gravado, com prazo para expirar, que é outra coisa: a pré-reserva do item d. E, durante a consulta, ela seguraria todas as salas devolvidas, atrasando os pedidos de reserva de todo mundo por causa de alguém que talvez desista.

**c) Tratar o `409` como um desfecho normal.**

O aplicativo deve dizer o que aconteceu ("a Peroba acabou de ser reservada para esse horário"), consultar de novo a disponibilidade para o mesmo intervalo e oferecer as salas que restam. Repetir o mesmo `POST` não adianta, porque a resposta será a mesma. A Análise de Trade-offs da Seção 12.2 deixou esse dever para todo programa que consulta e depois reserva.

**d) Onde a disputa é intensa e a escolha é demorada.**

Venda de ingressos e de assentos, reserva de hotel com pagamento: o cliente escolhe, preenche dados, paga, e perder o lugar no meio do caminho é inaceitável. Os custos:

- **um estado novo**, a pré-reserva, com o seu prazo, que a restrição `EXCLUDE` do Capítulo 8 também precisa considerar;
- **a expiração**, que não cabe em uma restrição (o "agora" não pode entrar nela) e pede uma tarefa periódica, ou uma verificação a cada leitura;
- **o abuso**: uma pessoa segurando todas as salas, o que pede um limite de pré-reservas por conta;
- **um contrato em dois passos**, segurar e confirmar, com novas respostas de erro e novos testes com o relógio.

Para salas de reunião, em que a escolha leva segundos e a disputa é rara, o `409` com uma nova consulta é mais barato.

### Pergunta 4 — Os testes que faltam

**a) Três testes de integração para a disponibilidade.**

Cada um grava as suas reservas e chama a rota com um *token*:

- **Sobreposição parcial ocupa.** Com a Aroeira reservada das 10:30 às 11:30, a consulta das 10h às 11h não devolve a Aroeira e devolve as outras salas ativas.
- **Fronteira do intervalo semiaberto.** Com a mesma reserva, a consulta das 11:30 às 12:30 **devolve** a Aroeira, e a consulta das 9:30 às 10:30 também: tocar o limite não é sobrepor.
- **Só confirmadas e só ativas.** Uma reserva cancelada no intervalo não ocupa a sala, e uma sala desativada não aparece, mesmo livre.

Dois testes da fatia web completam o quadro, sem banco: um domingo recebe `422` com `"regra": "RN05"`, e um `+01:00` codificado como `%2B01:00` recebe `200`.

**b) Hoje, só o do instantâneo, e pelo motivo errado.**

O nome do dono teria de chegar ao `AgendaSalaItemResponse`, e o esquema publicado mudaria. O `ContratoOpenApiTest`, do Capítulo 14, falharia, mas como falha qualquer mudança de contrato, e pode ser "consertado" copiando o arquivo novo por cima (Pergunta 1 do Capítulo 14). O teste que diz **por que** a mudança é proibida confere a agenda contra o JSON exato, de modo estrito, com o nome da regra no nome do teste: `agendaNaoMostraODonoRn08`. Antes dele, há uma barreira de tipo: o dono não está no `PeriodoOcupado`, e a mudança teria de atravessar a fronteira entre os módulos, no `record` declarado em `sala` e na implementação que mora em `reserva`.

**c) A consulta precisa do banco; a composição, não.**

Os três testes do item a precisam do PostgreSQL, porque o que eles conferem está na consulta: a comparação, o filtro por estado, o semiaberto. A conversão da data da agenda em dois instantes, conferida no banco com uma reserva que começa à meia-noite do dia seguinte, também. Com um dublê de `ConsultaOcupacaoSala`, um teste unitário do `SalaService` confere o resto: as regras de período antes de qualquer pergunta (`verifyNoInteractions(ocupacao)` para o domingo), a subtração das ocupadas das ativas, o `404` da agenda para uma sala inexistente, os instantes de início e fim do dia passados à interface e a volta no *offset* do prédio.

**d) Porque o dublê substitui justamente a consulta.**

O dublê responde o que o teste mandou responder. Ele prova que o `SalaService` usa bem a resposta, e nada sobre ela estar certa. Trocar `<` por `<=` na consulta com `exists`, esquecer o filtro por `CONFIRMADA` ou inverter `:inicio` e `:fim` deixaria todos os testes com dublê verdes. Só um teste contra o PostgreSQL de verdade, com as migrações aplicadas, executa a consulta. E nem ele diz se a consulta usa o índice: isso foi medido com o `EXPLAIN` do arquivo `consultas.sql`.

### Próximos Passos de Evolução

- **Os testes das duas rotas**, com o desenho da Pergunta 4. É o provisório que o capítulo assumiu.
- **Reserva privada.** Uma marca na reserva que faz a agenda mostrar "Ocupado" no lugar do título. A decisão mora em `reserva`, ao montar o `PeriodoOcupado`; a agenda não muda.
- **Procurar horários.** "A próxima hora livre desta sala nesta semana" é outra pergunta, que percorre a agenda e aplica as regras a cada candidato. Pede uma rota nova, e não um afrouxamento da disponibilidade.
- **Filtros na disponibilidade.** Capacidade mínima e recursos ("com videoconferência") reaproveitam os filtros do catálogo do Capítulo 11.
- **Agenda da semana**, com envelope desde o nascimento, porque a lista deixa de ter teto.
- ***Cache* curto da disponibilidade**, se a consulta virar o ponto mais lido do sistema. Ele piora a fotografia, que fica alguns segundos mais velha, e o `409` continua sendo a garantia.
