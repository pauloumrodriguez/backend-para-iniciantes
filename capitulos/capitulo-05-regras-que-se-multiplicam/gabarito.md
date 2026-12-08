# Gabarito do Capítulo 5 — Quando as Regras se Multiplicam

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

### Pergunta 1 — A regra número 16

**a) Na família das regras de reserva, embora não use a sala.**

As regras de período decidem só com o intervalo e o relógio, e moram em `sala`, porque a consulta de salas livres também as usa. A regra nova precisa das **outras reservas** do usuário, um dado que só `reserva` tem, e não faz sentido na consulta de salas livres. Ela entra em `RegraValidacaoReserva`, no módulo `reserva`, depois da busca da sala, mesmo sem olhar para a sala. A família não é definida por "usa a sala", e sim por "precisa de algo além do intervalo".

**b) De quem está pedindo.**

`DadosValidacaoReserva` traz a sala, o intervalo e o número de participantes, e não diz **quem** pede. Duas formas de fornecer o dado:

- **O serviço conta e entrega a contagem**, em um campo `reservasPendentesDoUsuario`. A regra fica trivial, mas a definição de "pendente" e a consulta saem da regra e vão para o serviço, que volta a conhecer uma regra pelo nome, exatamente o que a Seção 5.4 tirou dele.
- **O `record` ganha o solicitante, e a regra pergunta ao repositório**, como a RN07 já faz para os conflitos. A regra fica com a sua definição e a sua consulta.

O ISP diz que nenhum cliente deve depender do que não usa, e um campo que só uma regra lê amplia o que todas as outras recebem e o que todo chamador precisa preencher. É a consequência negativa que o ADR-003 já registrava. A diferença está no **tipo** de campo: uma contagem feita sob medida para uma regra é um detalhe dela vazando para todos; o solicitante é um fato do pedido, tão natural quanto o intervalo, e serve a regras futuras parecidas. A segunda forma é a que respeita o espírito do princípio.

Um cuidado: no reagendamento, que usará a mesma lista, a reserva em edição não pode contar contra o próprio dono, como a RN07 já a ignora.

**c) No desenho do livro, quase nada; no da Seção 5.2, o método inteiro.**

Com o desenho do livro, entra uma classe nova e uma linha na `OrdemDasRegrasDeReserva`. O `ReservaService` só muda na linha que monta o `record`, para passar o solicitante, e a mudança vem do dado novo, e não da regra. A partir do Capítulo 6, nem a linha da lista existe: basta a classe, com o seu `@Order`.

Com o método único da Seção 5.2, seria preciso abrir as 66 linhas, entender as seis condicionais, encontrar o lugar da sétima, acrescentar mais uma dependência ao construtor e escrever um teste que monta o caso de uso inteiro para chegar à condição nova. E, quando o reagendamento existisse, repetir tudo na cópia.

**d) Nada neste capítulo impede, e a pergunta pertence ao Capítulo 8.**

Os dois pedidos chegam juntos, cada um conta 2 reservas pendentes, os dois passam e os dois gravam. Marina fica com 4. É o *write skew* do Capítulo 2: duas operações leem o mesmo conjunto, conferem uma condição sobre ele e gravam coisas diferentes. A trava da sala, que o Capítulo 8 vai construir, não ajuda, porque os pedidos são para **salas diferentes** e esperam em filas diferentes. O conjunto a proteger aqui são as reservas de Marina, e o ponto de espera teria de ser a linha do **usuário**, como o Capítulo 13 faz com os administradores na RN15. É o mesmo raciocínio que levou o livro a aceitar a janela de Carlos: travar o usuário em toda criação de reserva tem um custo, e a regra nova teria de justificá-lo.

### Pergunta 2 — Uma interface só

**a) Depois da busca da sala, e um pedido com dois defeitos muda de resposta.**

A lista única recebe `DadosValidacaoReserva`, que contém a sala já localizada, e só pode ser percorrida depois da busca. Um pedido com o intervalo impossível para a sala 99 passa a receber "sala não encontrada", e não a recusa pelo intervalo, que é o problema mais básico. E todo pedido com o intervalo impossível passa a custar uma busca inútil. O teste `intervaloImpossivelERecusadoAntesDeProcurarASala` detecta a mudança: ele pede a sala 99 para um sábado e espera `FORA_DO_HORARIO_DE_FUNCIONAMENTO`.

**b) Toda regra passa a ter de saber em que passada está.**

Na primeira passada, a sala é nula, e as regras de reserva precisam se defender dela: um `if (dados.sala() == null) return;` em cada uma, ou um `NullPointerException` à espera de alguém que esqueça. Na segunda passada, as regras de período rodam de novo, à toa. E quem escreve uma regra nova precisa saber de um contrato que nenhum tipo expressa: "esta regra deve tolerar a sala nula e só agir quando ela vier". A interface diz que a regra recebe uma sala, e a verdade é que às vezes recebe e às vezes não. As duas interfaces dizem a mesma coisa com tipos, e o compilador passa a conferir.

**c) Uma sala de mentira.**

A consulta de salas livres tem um intervalo e nenhuma sala escolhida. Para rodar as regras de período pela interface única, ela teria de montar um `DadosValidacaoReserva` com uma sala fictícia, ou nula, e um número de participantes inventado. É a definição de depender do que não se usa, o ISP violado na forma mais literal. Com `RegraValidacaoPeriodo`, que recebe só o intervalo, o Capítulo 12 chama as regras diretamente.

### Pergunta 3 — A sala como agregado

**a) Milhares de reservas, e o agregado deixaria de ser agregado.**

A Seção 5.6 estimou cerca de 2 mil reservas por ano para a sala 3, nenhuma apagada (RN10). Em dois anos, criar **uma** reserva carregaria umas 4 mil, e o custo cresce para sempre.

Restringir às futuras alivia a carga, e muda a natureza do objeto. Um agregado é uma unidade de consistência carregada e gravada **inteira**. Uma sala com "algumas das suas reservas", escolhidas por um filtro, é um recorte montado por uma consulta, e a invariante passa a depender de a consulta trazer as reservas certas. Levado ao fim, o filtro traz só as reservas que se sobrepõem ao intervalo pedido, e o agregado vira o que o livro já faz: perguntar ao repositório se há conflito, com mais vocabulário.

**b) Não.**

Cada pedido carrega a sua cópia da agenda, confere a RN07 sobre ela, e as duas cópias dizem "livre". As duas reservas são gravadas. É a Caixa de Destaque da Seção 5.2, com o código mudado de lugar. Um agregado protege a sua invariante **na memória de um processo**; para valer entre processos, a gravação precisa de um mecanismo de concorrência, como uma versão na raiz conferida na gravação, ou uma trava. É o trabalho do Capítulo 8, que o agregado não dispensa.

**c) O objeto de valor `Periodo`.**

`Periodo(inicio, fim)` com o método `sobrepoe`, e com `duracao`, dá nome à fórmula da RN07 e à conta da RN04, testáveis em uma linha, sem montar sala nem serviço. Entraria como um `record` usado pelas regras de período e pela de conflito. Pela regra da Seção 5.4, uma peça usada por dois módulos mora no módulo de que o outro já depende: `Periodo` ficaria em `sala`, ao lado das regras de período, e `reserva` o usaria. Quando a verificação de conflito virar consulta ao banco, no Capítulo 7, a fórmula passa a ser escrita também em SQL, e o `Periodo` continua servindo ao resto.

**d) Uma invariante que envolva várias reservas da mesma sala e caiba em um recorte pequeno.**

O ADR-003 manda revisitar "quando surgirem invariantes que envolvam várias entidades e não caibam em uma verificação por pedido". Exemplos plausíveis: um intervalo de limpeza que dependa da reunião anterior **e** da seguinte, um máximo de horas de uso por sala por dia, ou reservas recorrentes, em que a série inteira precisa ser aceita ou recusada junta. Repare que nenhum desses pede a sala com toda a história: pedem um agregado pequeno e limitado, como a **agenda de uma sala em um dia**, com algumas reservas. Um agregado assim é carregável, tem uma invariante própria e pode ter uma versão na raiz. O agregado que a proposta descreve continua grande demais; um agregado menor pode valer a pena quando o domínio o pedir.

### Pergunta 4 — O relatório de ocupação

**a) Sim.**

A Seção 5.5 lista os casos em que o *Transaction Script* brilha, e um relatório somente leitura está entre eles. O relatório não altera estado, não tem regras que se repetem em outras operações, não disputa dados com outros pedidos e responde a uma pergunta só. As classes do caminho escolhido seriam cerimônia sem nada a proteger.

**b) Em `reserva`.**

O relatório lê salas e reservas. Pelo mapa do Capítulo 3, `reserva` pode depender de `sala`, e o contrário é proibido: em `sala`, o relatório precisaria ler reservas e criaria a seta proibida. Em `reserva`, ele enxerga as duas coisas na direção permitida. Se os relatórios se multiplicarem, um módulo próprio no topo do mapa, que depende de `reserva` e de `sala` e de que ninguém depende, é a evolução natural.

**c) Que a janela não é um detalhe da regra, e sim um fato da instituição.**

Enquanto só a RN05 usava as constantes, guardá-las dentro da regra parecia natural. Um segundo consumidor mostra que elas descrevem **a instituição**, e que duas cópias (uma na regra, outra no relatório) divergiriam no dia em que o prédio passasse a abrir às 7h. O Capítulo 2 já dizia que o fuso e a janela são configuração da instituição. O Capítulo 6 as tira da regra e as leva para a configuração do sistema, em `ReservasProperties`, de onde a regra e o relatório podem lê-las.

**d) Talvez ainda sirva; os sinais dizem quando parar.**

Descontar feriados e manutenções acrescenta dois cadastros e duas subtrações. O método cresce, e pode continuar legível. Os sinais de que a forma se esgotou:

- **O conhecimento passa a ser compartilhado.** O calendário de feriados também interessa à RN05, que hoje aceita reservas no Natal. Se o relatório e a regra calcularem "dias úteis" cada um à sua maneira, é a cópia do Capítulo 3 de novo, e o cálculo merece um dono.
- **Os testes ficam caros.** Conferir o desconto de um feriado exige montar salas, reservas e manutenções só para chegar a uma subtração.
- **Surgem vários motivos para mudar.** O método muda quando muda a janela, quando muda o calendário, quando mudam as regras de manutenção e quando muda o formato do relatório.

Quando aparecerem, extrai-se o que é compartilhado, como um calendário institucional que responda "quantas horas úteis tem este mês para esta sala", e o relatório volta a ser um roteiro curto que o consulta.

### Próximos Passos de Evolução

- ***Specifications* combináveis.** Quando as regras passarem a depender umas das outras ("a RN05 não vale para administradores em salas de treinamento"), o padrão *Specification*, de Evans e Fowler, permite combinar condições com `e`, `ou` e `não`, sem condicionais espalhadas. É a primeira cláusula do "Quando revisitar" do ADR-003.
- **Motores de regras.** Se as regras tiverem de ser mudadas por pessoas que não programam, um motor de regras, como o Drools, tira as regras do código compilado. O preço é alto: outra linguagem, outro ciclo de testes e regras que nenhum compilador confere.
- **Todas as violações de uma vez.** A falha rápida devolve uma regra por vez. Algumas APIs preferem acumular todas as violações de regra e devolvê-las juntas, como o livro já faz com os erros de forma (Capítulo 9). Exige mudar o contrato das regras, que passariam a devolver resultados em vez de lançar exceções.
