# Gabarito do Capítulo 3 — A Decisão do Dia Zero

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

As respostas usam o mapa de módulos e as quatro regras de dependência da Seção 3.2. Nos cenários com horários, vale a convenção do Capítulo 2: fuso institucional de São Paulo (`-03:00`).

### Pergunta 1 — Três atalhos

As três propostas têm a mesma anatomia: resolvem um problema real, economizam algumas horas e desrespeitam uma regra do mapa. Nenhuma parece desastrosa sozinha, e é assim que uma *Big Ball of Mud* se forma.

**a) `sala` lendo os dados de reservas.**

*Regras quebradas:* a 1, porque `sala` passaria a depender de `reserva`, contra a direção do domínio; e a 4, porque `reserva` já depende de `sala`, e a seta nova fecha um ciclo.

*Risco:* não é de concorrência, porque a consulta continuaria na mesma transação. O risco é o **significado**. "Reserva pendente" tem uma definição precisa, que pertence a `reserva`: confirmada e com `fim > agora`, o que inclui as **em andamento**. Montando a pergunta por conta própria, `sala` pode escrever `inicio > agora`, só as futuras, e Ana conseguiria desativar a sala 3 às 9h com Rafael lá dentro, em uma reunião que vai até as 10h. E qualquer mudança na forma como `reserva` guarda os dados, como um status novo, mudaria em silêncio o comportamento da RN11 em outro módulo.

*O caminho certo:* perguntar sem depender. O Capítulo 11 o constrói: `sala` declara, na própria língua, a pergunta de que precisa ("esta sala tem reservas pendentes?"), e `reserva` a implementa, ao lado das outras perguntas que usam a mesma definição de "pendente".

**b) A fórmula da RN07 copiada para `comum`.**

*Regras quebradas:* a 2, porque `comum` não guarda regra de negócio, e a fórmula que decide se duas reservas conflitam é a mais importante do sistema; e a disciplina da caixa da Seção 3.2: cada regra tem um dono, que os outros chamam e nunca copiam.

*Risco:* cópias divergem, e a única dúvida é quando. Na v2, a instituição passa a exigir 15 minutos de intervalo para limpeza entre reservas. A equipe muda a RN07 em `reserva` e esquece a cópia. A disponibilidade passa a anunciar a sala 3 livre às 11h, logo depois de uma reunião que termina às 11h; o cliente faz o que a API sugeriu e recebe `409` com `RN07`. A mesma pergunta ganhou duas respostas, e nenhum teste da RN07, sozinho, falhou.

E a restrição de exclusão do Capítulo 8, que também codifica a RN07? É uma redundância **deliberada**, de outra natureza: documentada, no banco, como última linha de defesa, nunca a fonte de uma resposta ao cliente, e conferida por testes que a amarram à regra. A cópia em `comum` é uma segunda fonte da verdade, sem dono.

**c) Um relatório em `usuario` que cancela reservas.**

*Regras quebradas:* a 1 e a 4, porque `usuario` passaria a depender de `reserva`, que já depende de `usuario`; e a de dados com dono: só `reserva` grava reservas, porque é ele quem aplica o ciclo de vida (RN09) e a auditoria (RN10) que acompanham cada gravação.

*Riscos:*

- **A versão ingênua nem funciona.** Mudar só o status é recusado pela restrição `ck_reservas_cancelamento_coerente` do Capítulo 7: uma reserva cancelada precisa de motivo, instante e autor. O perigo está no conserto apressado, com um motivo genérico e um administrador qualquer como autor. A partir dali, a auditoria **mente**: Ana aparece como autora de cancelamentos que nunca fez.
- **O ciclo de vida é ignorado.** Um filtro descuidado alcança reservas já canceladas e sobrescreve o motivo e o autor do cancelamento original.
- **A concorrência também.** O cancelamento oficial trava a reserva antes de decidir. Gravando por fora, o relatório reabre a porta para a atualização perdida.
- **Um "relatório" que escreve** é um alarme por si só. Exposto como `GET`, viola a semântica de verbo seguro do Capítulo 1: um pré-carregamento cancelaria reservas.

E o relatório seria raro: a RN15 já recusa desativar quem tem reservas pendentes, e esse tipo de reserva só nasce pela janela aceita da Pergunta 4 do Capítulo 2. A ferramenta para ela existe: o administrador cancela pela rota oficial, com motivo.

**d) Os sintomas, e onde a fórmula mora.**

Em seis meses, os sintomas da caixa da Seção 3.2 apareceriam todos:

- **Ciclos:** `sala ⇄ reserva` e `usuario ⇄ reserva`. Os três módulos de domínio viram um bloco que não se entende, testa ou extrai por partes.
- **Mudanças em cascata:** mudar a definição de "pendente" ou a RN07 exige mexer em `reserva`, `sala` e `comum`, e alguém sempre esquece um.
- **Regras sem dono:** "quem garante que todo cancelamento registra motivo e autor?" passa a ter a resposta "depende de por onde ele entrou".
- **Um `comum` que só cresce:** depois da RN07, a próxima candidata é a janela de funcionamento.
- **Testes que exigem o sistema inteiro:** nenhum módulo de domínio roda sem os outros dois.

E dois sintomas que chegam pelos usuários: reclamações "intermitentes" de que a disponibilidade anuncia salas que a criação recusa, e uma auditoria em que ninguém confia. O tempo poupado na entrega é pago, com juros, em cada mudança seguinte: é a definição de **dívida técnica**.

Para a proposta (b), a fórmula fica em **`reserva`**, dono das reservas e da RN07, no repositório que já responde ao conflito. A disponibilidade, que pertence a `sala`, a alcança pela mesma técnica do item (a): `sala` declara a pergunta ("quais salas estão ocupadas neste intervalo?"), e `reserva` a responde com o mesmo predicado. No projeto, é a interface `ConsultaOcupacaoSala`, declarada em `sala` e implementada em `reserva` (Capítulos 11 e 12).

### Pergunta 2 — A divisão em serviços

**a) A intercalação que aceita as duas operações.**

A sala 3 começa sem reservas pendentes, e cada serviço confere certo, na sua transação:

| Instante | Ana desativa a sala 3 (Serviço de Salas) | Marina reserva a sala 3 (Serviço de Reservas) |
| :---: | :--- | :--- |
| t1 | Pergunta ao Serviço de Reservas: "a sala 3 tem reservas pendentes?". Não. | |
| t2 | | Pergunta ao Serviço de Salas: "a sala 3 está ativa?". Sim, capacidade 10. |
| t3 | | Confere conflitos no seu banco: nenhum. Grava a reserva para segunda-feira e responde `201`. |
| t4 | Grava a sala como inativa e responde `204`. | |

O resultado é uma sala inativa com uma reserva futura. A **RN11** foi violada, e o propósito da **RN06** também: a reserva foi aceita sobre um estado da sala que deixou de valer antes de ela produzir efeito. Com uma redução de capacidade no lugar da desativação, a mesma estrutura produz uma sala de 6 lugares com uma reunião de 8 (RN14).

É o *write skew* do Capítulo 2, espalhado por dois bancos, e nenhuma trava ajuda, porque não há trava **comum**. O Serviço de Salas pode travar a sala no banco dele, mas o fluxo de Marina nunca passa por ali: ele só **perguntou**, e a resposta é um retrato que envelhece no caminho. Se t4 viesse antes de t2, Marina receberia um `422` correto. O defeito depende da ordem exata dos eventos, e por isso é intermitente e difícil de reproduzir.

**b) Sim, mas sozinha.**

A RN07 continua garantível, porque tudo o que ela lê e grava (as reservas de uma sala) mora no mesmo banco. Muda o mecanismo: o livro trava a **linha da sala**, e essa linha agora mora no outro banco. O Serviço de Reservas precisa de um ponto de espera próprio, como a restrição de exclusão promovida de defesa a garantia principal, uma linha por sala só para servir de trava, ou o isolamento `SERIALIZABLE`, com novas tentativas.

O que ele deixa de garantir sozinho:

- **A garantia combinada.** Hoje, uma trava protege RN06, RN07, RN11, RN13 e RN14 juntas. Depois da divisão, a RN06 e a RN13 dependem de dados remotos, e a RN11 e a RN14 moram no outro serviço, sem enxergar as reservas na mesma transação.
- **A integridade referencial.** `reservas.sala_id` não pode ser chave estrangeira para uma tabela de outro banco, e uma reserva pode apontar para uma sala que não existe.
- **A própria disponibilidade.** Com o Serviço de Salas fora do ar, ninguém cria reservas, a menos que se guarde uma cópia dos dados das salas, o que leva ao item d.

**c) Uma Saga, e as marcas que ela deixa.**

| Passo | Serviço | Transação local | Compensação |
| :---: | :--- | :--- | :--- |
| 1 | Reservas | Confere a RN07 e grava a reserva com um status novo, `PENDENTE`, que já ocupa o horário | Marcar a reserva como cancelada |
| 2 | Salas | Trava a sala, confere RN06 e RN13 e registra a ocupação, para que RN11 e RN14 a enxerguem | Remover o registro de ocupação |
| 3 | Reservas | Muda `PENDENTE` para `CONFIRMADA` | Se falhar, compensam-se os passos 2 e 1 |

O domínio muda para acomodar a Saga. Surge um status que a v1 não tem, e com ele uma decisão difícil: a reserva pendente bloqueia o horário? Se não bloquear, duas pendentes para o mesmo horário podem ser confirmadas, e o *double booking* volta; se bloquear, uma reserva que será rejeitada segundos depois recusa pedidos legítimos. E o contrato muda: ou o `POST` responde `202 Accepted` antes de a Saga terminar, com um recurso para o cliente acompanhar, ou a requisição espera todos os passos, com mais latência e o risco da "resposta que se perdeu".

**O estado visível:** a Saga não tem isolamento. Marina vê na sua lista uma reserva `PENDENTE` que pode desaparecer; a agenda da sala mostra ocupado um horário que talvez fique livre; e Rafael, pedindo o mesmo horário, recebe `409` por causa de uma reserva que será compensada. Recusado por um fantasma.

**A marca na auditoria (RN10):** compensar não é desfazer. A reserva rejeitada fica no histórico como criada e cancelada, com um motivo como "sala inativa", embora, para o negócio, nunca tenha existido, e as estatísticas de cancelamento passam a misturar decisões de pessoas com falhas de coordenação. E quem é o autor? A RN10 exige um, e a restrição `ck_reservas_cancelamento_coerente` também. As saídas são um "usuário do sistema" fictício, afrouxar a restrição ou um status novo, `REJEITADA`: todas são mudanças no domínio causadas só pela infraestrutura. Uma Saga não é uma transação distribuída mais barata: é um **processo de negócio com desfazimentos explícitos**.

**d) A cópia diz "pode" quando a verdade já é "não pode".**

Quinta-feira, 10h30: uma infiltração obriga Ana a desativar a sala 3. O Serviço de Salas aceita e publica "sala 3 desativada". O entregador de mensagens está lento, ou o consumidor está fora do ar durante uma implantação, e a mensagem leva 15 minutos. Nesse intervalo, o Serviço de Reservas consulta a cópia, vê a sala ativa e aceita três reservas para a semana seguinte, uma delas de Marina, segunda-feira às 14h. A cópia é corrigida quando a mensagem chega, e as reservas continuam lá. Na segunda-feira, a equipe de Marina está diante de uma sala interditada: a terceira dor de Ana, que o sistema existia para eliminar.

Por que é especialmente grave com salas físicas:

- **O recurso é físico, exclusivo e datado.** O erro vira pessoas diante de uma porta, em um horário que passa. Um contador de curtidas atrasado não prejudica ninguém, e um preço desatualizado em uma loja é revalidado no fechamento do pedido. Aqui, a reserva **é** o fechamento do pedido.
- **"Eventual" não tem prazo garantido.** Com o entregador fora do ar, a janela dura horas.
- **A violação é silenciosa.** Detectá-la exige um processo de reconciliação que procure reservas em salas inativas e as cancele, e isso muda a natureza da RN11, que deixa de **impedir** para **detectar e reparar**.

O atraso no outro sentido, uma reativação que demora a chegar, só produz recusas indevidas: irritantes, e inofensivas. O risco mora na direção em que a cópia diz "pode".

### Pergunta 3 — Segunda-feira, 8h, sem servidores

**a) As conexões acabam, e as respostas viram loteria.**

Como cada instância leva segundos para iniciar, os pedidos que chegam nesse tempo não encontram instância livre, e a plataforma cria mais. Centenas de instâncias passam a existir juntas, cada uma com a própria conexão. O PostgreSQL aceita 100 por padrão, algumas reservadas à administração, e recusa as seguintes **na hora**, com o erro de clientes demais.

As que conseguiram conexão seguem normalmente: `200` para a disponibilidade; `201`, `409` ou `422` para as criações. As que não conseguiram falham com um erro inesperado: `500`, se a falha acontece dentro do código, com o corpo genérico do livro; ou um `502`, `503` ou `504` do *gateway* da plataforma, se a instância nem chega a iniciar ou estoura o tempo limite, fora do formato de erros da API, e então o RNF04 também cai. Quem falha é aleatório, e os clientes que recebem erro tentam de novo, aumentando a carga no pior momento. E uma criação gravada cuja resposta se perdeu no tempo limite será repetida e receberá `409` com `RN07`, por conflitar consigo mesma: a Pergunta 1 do Capítulo 1, em escala.

**b) Porque quem espera segura uma conexão.**

As 60 precisam da trava da mesma linha, a da sala 3, e se enfileiram. A primeira cria a reserva das 10h; cada uma das seguintes, na sua vez, encontra o conflito e recebe `409` com `RN07`, ou desiste depois de 3 segundos e recebe `409` do tipo `recurso-ocupado` (Capítulo 8).

O agravante é que **cada requisição que espera continua segurando a sua conexão**: até 59 conexões, mais da metade do limite do banco, paradas na mesma linha. A plataforma vê funções mais lentas e pedidos acumulados, e cria mais instâncias, que pedem mais conexões, que esgotam o limite mais depressa. O ciclo se realimenta. Com o banco sobrecarregado, até a transação que tem a trava fica mais lenta, e mais esperas passam dos 3 segundos.

Para ser justo: no monólito, as mesmas 60 também esperam pela mesma trava, cada uma ocupando uma conexão do *pool*, e o Capítulo 16 mostra um *pool* esgotado assim. A diferença está nos limites. O banco nunca vê mais de 30 conexões (3 instâncias com *pools* de 10), o excedente espera em uma fila **dentro da aplicação**, e cada `409` devolve a conexão para o próximo. A disputa existe nos dois modelos; no monólito, ela acontece dentro de limites que a equipe escolheu.

**c) A correção foi preservada; a disponibilidade, não.**

**Correção:** cada função que obteve conexão rodou uma transação local, com a trava da sala; no máximo uma reserva foi criada para a sala 3 às 10h; nenhuma operação ficou pela metade, porque as que falharam foram desfeitas. O RNF01 pede que nenhuma combinação de requisições simultâneas produza um estado que viole uma regra, e nenhuma produziu.

**Disponibilidade:** muitas requisições legítimas receberam erros que nada dizem sobre o pedido. Correção é **nunca dizer "sim" quando deveria dizer "não"**; disponibilidade é **responder**. Um sistema que recusasse tudo seria perfeitamente correto e inútil. Repare na diferença entre os códigos: o `409` por tempo de espera é uma resposta prevista e documentada, o sistema se protegendo; o `500` por falta de conexões é uma falha de capacidade que nenhum cliente sabe interpretar. E um sistema de reservas que falha justamente na segunda-feira às 8h falha com os seus usuários, ainda que nenhuma regra tenha sido violada.

**d) As duas atenuações remontam o monólito, peça por peça.**

**O intermediário de conexões** fica entre as funções e o banco, com poucas conexões reais, emprestadas a cada transação.

- *Resolve:* o banco nunca passa do número configurado; o excedente espera na fila do intermediário, em vez de ser recusado.
- *Custa:* um componente a mais para operar, dimensionar e pagar, um salto a mais de latência e um ponto de falha que pede redundância. O empréstimo por transação quebra configurações de sessão; o desenho do livro sobrevive, porque o tempo de espera da trava usa `SET LOCAL lock_timeout`, que vale só para a transação (Capítulo 8). E as funções que esperam na fila continuam em execução, cobradas pelo tempo parado.

**As instâncias pré-aquecidas** mantêm um número fixo de instâncias prontas.

- *Resolve:* a inicialização a frio, até esse número. Como o pico de segunda-feira é previsível, o aquecimento pode até ser agendado.
- *Custa:* paga-se pelas instâncias paradas, o que desfaz boa parte do argumento econômico; acima do número, a inicialização a frio volta. E as conexões **não** se resolvem: sem o intermediário, instâncias aquecidas seguram conexões ociosas, e o problema pode piorar.

Somadas, as duas dão um conjunto fixo de processos sempre iniciados, com uma fila limitada de conexões diante do banco. É o que o monólito modular já oferecia: instâncias de longa duração, um *pool* por instância, uma fila na aplicação com tempo limite, e escala por instâncias acrescentadas de propósito. O *serverless* chega ao mesmo lugar com duas peças a mais.

A regra prática vale para o monólito também: **instâncias × tamanho do *pool* fica abaixo do limite de conexões do banco, com folga** para *migrations* e administração. Doze instâncias com *pools* de 10 somariam 120, e o monólito sofreria o mesmo problema. A vantagem dele não é ser imune: é que a conta é explícita, e está nas mãos da equipe.

### Pergunta 4 — O que decidir hoje

**a) Só o item (i).**

Pelo critério do último momento responsável, decide-se agora o que, adiado, já eliminaria uma alternativa importante ou ficaria caro demais de desfazer. O item (i) é a topologia: em quantas peças o sistema se divide e onde moram os dados. Dela depende que garantias são possíveis, e qualquer linha de código já assume uma resposta. Mudá-la depois custa meses.

Os outros têm gatilho, e esperar rende informação:

- **(ii) Qual banco:** a topologia já disse "um banco transacional"; o produto espera até os dados precisarem sobreviver a um reinício, quando as perguntas que as regras fazem aos dados já são conhecidas (Capítulo 7).
- **(iii) REST ou outra forma:** espera o primeiro programa de fora precisar chamar o sistema (Capítulo 9). A exceção da Análise de *Trade-offs* da Seção 3.6 vale aqui: se outra equipe já depende do contrato desde o primeiro dia, ele se decide cedo.
- **(iv) Pastas dentro de cada módulo:** espera o núcleo virar um processo que sobe e responde (Capítulo 6). O mapa **entre** módulos, que faz parte do item (i), se decide hoje; a organização **dentro** de cada um, não.
- **(v) Notificações:** são da segunda versão, e não se constrói para uma necessidade que talvez mude até lá. A cláusula "Quando revisitar" do ADR-001 já as prevê.

**b) Exemplo: o banco de dados.**

O gatilho é a primeira necessidade de que os dados sobrevivam a um reinício do processo. Até lá, o provisório é o mais simples que funciona, **atrás de uma fronteira**: as reservas ficam em uma lista na memória, dentro de uma classe que só responde a perguntas ("há conflito nesta sala, neste intervalo?"), e as regras falam com essa classe, e nunca com a lista. Quando o banco chegar, troca-se a classe, e as regras não mudam. E o provisório é **anotado**, na tabela O que Ficou Provisório do capítulo, com o motivo, o gatilho e o capítulo que o aposenta. É o que os Capítulos 4 e 7 fazem.

**c) As três perguntas, aplicadas.**

1. **Algo novo no sistema?** Sim. O sistema passa a depender de um serviço externo, o provedor de e-mail, a primeira chamada para fora, e a precisar de trabalho feito **depois** da resposta. Não exige outro banco nem um intermediário de mensagens: uma tabela de eventos no mesmo banco e uma tarefa periódica dentro da própria aplicação bastam no começo.
2. **Em que módulo, e quem depende de quem?** Em um módulo novo, `notificacao`. Ele depende de `reserva`, para saber dos cancelamentos, e de `usuario`, para o e-mail do dono; ninguém depende dele. Entra no topo do mapa, e o mapa continua sem ciclos:

   ```text
           notificacao
            |       |
            v       |
         reserva    |
          |    |    |
          v    v    v
        sala   usuario
   ```

   `reserva` não chama `notificacao`: **anuncia um fato** ("a reserva 42 foi cancelada por Ana, às 10h12, com este motivo") sem saber quem escuta. Notificações mudam muito (textos, canais, provedores), e a seta ao contrário faria o núcleo que carrega o RNF01 depender da periferia mais volátil do sistema. A política também fica em `notificacao`: avisar o dono só quando quem cancelou foi outra pessoa, por exemplo.

3. **Por que fora da transação do cancelamento?** Três razões, e cada uma bastaria:
   - **A trava ficaria presa ao e-mail.** O cancelamento trava a reserva até o fim da transação. Com um provedor que leva 8 segundos para responder, um reagendamento simultâneo espera 3 e recebe `recurso-ocupado`, e cada envio lento segura uma conexão do *pool*.
   - **A falha do e-mail derrubaria o cancelamento.** Com o provedor fora do ar, a transação é desfeita, e ninguém cancela reservas por causa de um servidor de e-mail.
   - **Um e-mail enviado não volta.** Se o envio acontece e a transação é desfeita depois, Marina recebe "sua reserva foi cancelada", e a reserva continua confirmada.

   A solução é a **caixa de saída transacional** (*transactional outbox*): o cancelamento grava, **na mesma transação**, uma linha em uma tabela de eventos de `reserva`; depois do *commit*, a tarefa de `notificacao` lê os eventos pendentes, envia e registra o que já enviou em uma tabela própria. Se a instância cair logo depois do *commit*, o evento está no banco e sai na volta. O preço é a entrega **pelo menos uma vez**: uma queda entre o envio e o registro reenvia o aviso, e o consumidor precisa reconhecer repetições pelo identificador do evento, a mesma ideia da chave de idempotência do Capítulo 1.

**d) Quando ninguém decide, alguém decidiu.**

Uma equipe adiou "como o código representa o tempo" sem anotar o gatilho. A primeira regra de calendário chegou, e quem a escreveu guardou as datas como data-hora **sem *offset***, no relógio da própria máquina, porque era o que o *framework* fazia por padrão. Seis meses depois, a instituição abre uma unidade em Manaus, e a decisão finalmente aparece na pauta. Tarde: os dados de seis meses são leituras de relógio sem lugar, e para metade deles ninguém sabe mais se foram gravados na máquina de quem desenvolvia, em São Paulo, ou no servidor de produção, em UTC. A alternativa "guardar instantes" não foi rejeitada por ninguém: deixou de existir para os dados que já estavam lá. Converter exige adivinhar, registro por registro.

O último momento responsável era o dia em que a primeira regra de calendário chegou ao código, e é por isso que o livro toma essa decisão justamente ali (Capítulos 4 e 5, ADR-007). O que se perde quando o momento passa é sempre o mesmo: **a escolha**. O sistema passa a ter uma decisão que ninguém tomou, ninguém registrou e ninguém consegue defender, e mudá-la custa uma migração de dados em vez de uma conversa. A tabela de gatilhos da Seção 3.6 e a de provisórios de cada capítulo existem para que todo adiamento tenha dono e data.

### Próximos Passos de Evolução

- **Testes de arquitetura automatizados.** As regras de dependência da Seção 3.2 podem virar testes que quebram o *build*. O ArchUnit expressa regras como "nenhuma classe de `sala` depende de `reserva`" ou "não há ciclos entre os módulos". O Spring Modulith reconhece os módulos pela estrutura de pacotes, confere as dependências e gera a documentação do mapa. A disciplina deixa de depender da memória da equipe.
- **Eventos entre módulos e caixa de saída.** O desenho da Pergunta 4 se generaliza: módulos que se comunicam anunciando fatos gravados na mesma transação que os produziu. O Spring Modulith oferece um registro persistente de publicações com esse propósito. Quando os consumidores saem do monólito, entra um intermediário de mensagens, como RabbitMQ ou Kafka, com garantias e modos de falha próprios.
- **Extração gradual (*Strangler Fig*).** O padrão, batizado por Martin Fowler, troca um sistema aos poucos: uma funcionalidade por vez é extraída, as requisições são redirecionadas, e o monólito encolhe sem reescrita total. As notificações seriam a primeira candidata, porque não participam do RNF01.
- **Réplicas de leitura.** Cópias do banco, atualizadas com um pequeno atraso, atendem consultas pesadas, como a disponibilidade nos picos. O atraso é aceitável para mostrar salas livres e **inaceitável** para as verificações que decidem gravações (RN06, RN07, RN11, RN13, RN14, RN15), que leem o banco principal, sob trava.
- **Dimensionamento de conexões.** A conta da Pergunta 3 se refaz a cada mudança no número de instâncias. Quando ele cresce muito, um intermediário como o PgBouncer passa a valer também para o monólito.
