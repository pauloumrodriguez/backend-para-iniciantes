# Gabarito do Capítulo 4 — A Primeira Regra

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

### Pergunta 1 — O relógio do sistema

**a) Primeiro, nada compila; depois, o resultado depende do dia.**

Sem o `Clock` no construtor, o `montar()` dos testes, que passa `Clock.fixed(AGORA, ...)`, deixa de compilar. Ajustada a construção, o serviço passa a ler o relógio da máquina, enquanto os testes continuam calculando os pedidos a partir de `AGORA`, quinta-feira, 3 de dezembro de 2026, 12h UTC. O que cada teste faz depende de quando ele roda:

| Teste | Antes de 03/12/2026, 12h UTC | Entre 03/12, 12h, e 07/12, 13h UTC | Depois de 07/12/2026, 13h UTC |
| :--- | :--- | :--- | :--- |
| `recusaInicioExatamenteAgora` | **Falha**: o início ainda está no futuro, e o pedido é aceito | Passa, porque o início está no passado | Passa, pelo mesmo motivo |
| `aceitaInicioUmSegundoDepoisDeAgora` | Passa | **Falha**: o início já passou | **Falha** |
| `criaAReservaDeMarina`, `oMesmoInstante...`, `aceitaDuracoes...` | Passam | Passam | **Falham** |
| `recusaDuracoesForaDosLimites`, `recusaSalaQueNaoExiste` | Passam | Passam | **Falham**: a RN03 recusa primeiro, com outro `Problema` |
| `recusaFimIgualAoInicio` | Passa | Passa | Passa |

O par mais revelador é o primeiro. Os dois testes existem para fixar a fronteira exata da RN03, "exatamente agora" é recusado e "um segundo depois" é aceito, e só um relógio parado permite falar em "exatamente agora". Com o relógio real, um dos dois sempre falha, e o outro, quando passa, passa pelo motivo errado: `recusaInicioExatamenteAgora` verde em 2027 confere que o passado é recusado, e não a fronteira.

**b) A partir de segunda-feira, 7 de dezembro de 2026, às 10h de São Paulo.**

Quando o relógio da máquina alcança 13h UTC desse dia, o início da reunião de Marina deixa de estar no futuro. O teste não esperava exceção nenhuma, e o relatório mostra um erro, e não uma asserção que falhou: uma `RegraNegocioException` com a mensagem "O início deve estar no futuro.", lançada de dentro do `ReservaService`. O desenvolvedor daquele dia não mudou uma linha, e a mensagem aponta para uma regra que está certa. É o teste que passa na quinta e falha no sábado, da Seção 2.4.

**c) Quanto a produção, ele tem razão. O que se perdeu foi o controle do tempo.**

`Instant.now()` e `Instant.now(Clock.systemUTC())` devolvem o mesmo instante, e em produção o comportamento é idêntico. O que se perde:

- **Testes determinísticos.** O resultado passa a depender do calendário, como o item a mostrou.
- **A possibilidade de testar fronteiras.** "Exatamente agora" só existe com o tempo parado. E as regras que vêm por aí precisam do mesmo controle: a RN05 pergunta o dia da semana, a RN09 pergunta se a reserva já começou.
- **A dependência declarada.** Com o `Clock` no construtor, a classe diz a quem a lê que depende do tempo. Com `Instant.now()`, a dependência fica escondida no corpo de um método.

É por isso que o livro mantém a disciplina de nunca chamar `Instant.now()` sem argumento, registrada no ADR-007 (Capítulo 5).

### Pergunta 2 — A regra dentro da entidade

**a) O "agora".**

Para conferir `inicio > agora`, o construtor teria de receber um `Clock` ou um `Instant` com o momento atual. A entidade deixa de ser um punhado de dados coerentes e passa a depender de uma fonte de tempo, e **todo** `new Reserva(...)`, de testes inclusive, teria de fornecê-la.

**b) O sistema não conseguiria reconstruir o próprio passado.**

Em janeiro de 2027, a reserva de Marina tem o início em dezembro, no passado. Se o construtor confere a RN03, reconstruí-la a partir do que foi gravado lança "O início deve estar no futuro.", e uma reserva legítima, parte do histórico, não pode mais ser lida. A causa é que a RN03 não é uma propriedade da reserva: é uma condição **do momento do pedido**. Uma reserva no passado é perfeitamente válida; um **pedido** para o passado, não.

Na prática, o *framework* de persistência do Capítulo 7 reconstrói as entidades por outro caminho, sem passar por esse construtor, e o problema muda de forma sem desaparecer: a promessa "é impossível criar uma reserva inválida" passaria a valer em um caminho e não no outro.

**c) Talvez, mas com um custo.**

A RN04 é uma propriedade do intervalo, e qualquer reserva, passada ou futura, dura entre 30 minutos e 4 horas. Ela caberia no construtor. O custo é **dividir as regras do pedido entre dois lugares**: a RN04 na entidade, a RN03 no serviço, e no Capítulo 5 mais quatro regras no serviço. Quem quiser saber o que a criação confere precisa abrir duas classes, a ordem das verificações fica partida, e uma mudança na duração máxima, que é uma decisão do negócio, passa a mexer no objeto que o sistema inteiro usa. E a entidade ficaria mais difícil de construir nos testes de outras regras. O livro mantém as regras do pedido juntas, e a entidade cuida só da coerência dos próprios dados, com os métodos de intenção que chegam nos capítulos seguintes.

### Pergunta 3 — Um segundo faz diferença

**a) Passaria no teste de 4h01; falharia no de 4h e 1 segundo.**

`toMinutes()` trunca. Quatro horas e um minuto são 241 minutos, mais que 240, e o pedido é recusado: o teste passa. Quatro horas e um segundo são 240 minutos e um segundo, e `toMinutes()` devolve 240, que não é maior que 240: a implementação **aceita** uma reserva longa demais. Só o teste de 4 horas e 1 segundo pega o defeito.

**b) Ali o truncamento erra para o lado certo.**

29 minutos e 59 segundos viram 29, menor que 30, e o pedido é recusado, como deveria. Trinta minutos exatos viram 30 e são aceitos. O defeito só aparece no limite **superior**, porque truncar arredonda para baixo: no limite inferior, arredondar para baixo empurra o valor para fora da faixa; no superior, para dentro. É o tipo de assimetria que um teste só de um lado nunca revela.

**c) Teste de borda usa o menor passo que o tipo representa, nos dois lados de cada limite.**

A especificação fala em minutos porque é a língua de quem a escreveu. O código compara `Duration`, que vai até o nanossegundo. Um bom valor de borda é o **primeiro valor representável além do limite**, ou pelo menos o menor passo que o sistema aceita na entrada, e não o primeiro valor na unidade do documento. Uma forma prática de escolher: perguntar que implementação **plausível e errada** o teste precisa derrubar, e escolher o valor que a separa da certa. Neste caso, "comparar minutos inteiros" é um erro plausível, e só o segundo a mais o separa da implementação correta.

### Pergunta 4 — A ordem das verificações

**a) `PERIODO_INCONSISTENTE`, com a mensagem "O fim deve ser posterior ao início."**

O `ReservaService` do capítulo confere a RN03 e a RN04 **antes** de procurar a sala. O pedido é recusado pelo intervalo, e a sala 99 nem chega a ser procurada. As regras de período só precisam do próprio pedido e do relógio, e por isso rodam primeiro.

**b) `RECURSO_NAO_ENCONTRADO`, e nenhum teste do capítulo percebe.**

Com a busca da sala primeiro, o mesmo pedido recebe "Sala 99 não encontrada.". Nenhum teste falha: `recusaSalaQueNaoExiste` usa um intervalo válido, e todos os testes de intervalo usam a sala 3, que existe. Nenhum combina os dois defeitos, e a ordem, que é comportamento visível para o cliente, não está protegida. O Capítulo 5 acrescenta o teste que faltava, `intervaloImpossivelERecusadoAntesDeProcurarASala`.

**c) Com um banco, conferir o intervalo antes evita trabalho, e depois evita espera.**

Quando procurar a sala for uma consulta, a ordem atual poupa uma ida ao banco para todo pedido que seria recusado de qualquer jeito, o que segue o princípio "da regra mais barata para a mais cara", registrado no ADR-003. E o argumento cresce no Capítulo 8, quando procurar a sala passa a ser **travá-la**: um pedido com o intervalo impossível entraria na fila da sala, e faria outros esperarem, só para ser recusado em seguida.

A ordem do colega seria preferível se as regras de período **dependessem da sala**. É o caso do fuso por sala, um dos próximos passos do Capítulo 2: se cada sala tiver o seu fuso, a janela de funcionamento só pode ser conferida depois de saber de que sala se trata, e a RN05 deixa de ser uma regra de período pura.

### Próximos Passos de Evolução

- **Testes baseados em propriedades.** Em vez de escolher valores de borda à mão, uma biblioteca como o jqwik gera centenas de intervalos e confere propriedades ("toda duração entre 30 minutos e 4 horas, inclusive, é aceita; toda outra é recusada"), e reduz o contraexemplo ao menor caso que falha.
- **Um tipo para o intervalo.** Um `record Periodo(Instant inicio, Instant fim)`, que se recusa a nascer com o fim antes do início e sabe calcular a própria duração, tira a RN03 parcial e a RN04 do caminho de quem as esquece. O Capítulo 5 discute essa ideia, emprestada do DDD.
- **Relógio para testes que avança.** Um `Clock` de teste que pode ser adiantado ("passaram 2 horas") permite verificar, no mesmo teste, a passagem de uma reserva de futura para em andamento, cenário que a RN09 vai precisar.
