# Gabarito do Capítulo 10 — Quem Está Pedindo

Parte do **Apêndice B — Gabarito dos Exercícios de Revisão e Próximos Passos de Evolução**.

### Pergunta 1 — O papel no token

**a) A RN12, por até duas horas.**

Uma conta desativada precisa perder o acesso na requisição seguinte. Com o estado gravado no *token*, o filtro acreditaria no "ativa" escrito no momento do *login*, e a conta desativada continuaria funcionando até o *token* expirar: até duas horas, a validade configurada. É a cópia do banco que envelhece, que a Seção 10.2 deixou de fora de propósito.

**b) Todos os de administrador, até o *token* expirar.**

O rebaixado continuaria listando todas as reservas, cancelando as de qualquer pessoa, editando e desativando salas e desativando contas, por até duas horas depois da mudança. E, como pode pedir um *token* novo a qualquer momento antes do rebaixamento, a janela começa no último *login* feito enquanto ainda era administrador.

**c) Impede, e não resolve.**

A assinatura garante **integridade**: o cliente não altera o papel sem invalidar a etiqueta. O problema não é falsificação, é **frescor**. O *token* é verdadeiro sobre o passado, e a Caixa-Preta da Seção 10.2 diz exatamente isso: a assinatura não garante que a afirmação continua valendo. Um *token* honesto e antigo é o que causa os itens a e b.

**d) Onde revogar na hora não é exigido, ou onde o *token* vive pouco.**

A proposta é a prática comum quando:

- **papéis e contas mudam raramente**, e uma janela de minutos é aceitável para o negócio;
- **os *tokens* vivem minutos**, renovados por um segundo *token* revogável, o que encurta a janela;
- **muitos serviços conferem o *token* sem acesso ao banco de contas**, como em uma arquitetura de microsserviços, em que a consulta por requisição seria cara ou impossível.

Não é o nosso caso: a RN12 pede "imediatamente", e o sistema tem um banco que já guarda a verdade a uma consulta de distância.

### Pergunta 2 — O segredo no repositório

**a) Emitir *tokens* válidos para qualquer conta.**

Com o segredo do HS256, qualquer pessoa assina uma carga como `{"sub": "admin@empresa.example", ...}`, e o filtro a aceita: a assinatura confere, a conta existe e está ativa. Quem lê o repositório vira administrador, e pode cancelar reservas, desativar salas e desativar contas em nome de outra pessoa.

**b) Não. Basta conhecer um e-mail.**

O *token* só afirma de quem é, e a senha participa apenas do *login*, que o atacante não precisa fazer. O filtro confere a assinatura e carrega a conta pelo e-mail. E o e-mail do primeiro administrador, no exemplo do livro, aparece na documentação. A senha protege a porta do *login*; o segredo protege todas as outras.

**c) Resolve para o futuro, se o novo valor não for parar no mesmo lugar.**

Com outro segredo, todo *token* assinado com o antigo deixa de conferir, os forjados inclusive. Mas três cuidados acompanham a troca:

- **o valor antigo continua no histórico do repositório**, para sempre; tirá-lo do arquivo não o apaga. Ele é considerado comprometido, e o novo vem do ambiente;
- **é preciso investigar o período de exposição**: o que foi feito com *tokens* forjados, nos registros de acesso;
- **o efeito para os usuários legítimos**: todos os *tokens* em uso deixam de valer ao mesmo tempo, e todos recebem `401` e precisam fazer *login* de novo. Com duas horas de validade, é um incômodo, e não um desastre. O Capítulo 16 mede a troca, que exige reiniciar a aplicação, e deixa como próximo passo a rotação com duas chaves, em que a antiga ainda confere por algumas horas.

**d) A propriedade sem padrão, conferida na partida.**

`segredo: ${RESERVAS_JWT_SEGREDO:}` não tem valor padrão, e o `JwtProperties` exige o campo preenchido. Sem a variável, a aplicação não sobe, com `APPLICATION FAILED TO START` e o motivo. O valor padrão posto no `application.yml` desarmou exatamente essa proteção: o sistema subiu "funcionando", com uma chave pública.

### Pergunta 3 — O `404` no lugar do `403`

**a) Que a reserva 42 existe, e que não é dele.**

A resposta não diz de quem é, em que sala ou quando. Mas confirma a existência, e com identificadores sequenciais isso tem valor: testando números, Carlos descobre quantas reservas o sistema tem e em que ritmo elas são criadas, um dado de negócio que ninguém lhe deu.

**b) A distinção entre "não existe" e "não é seu".**

Com `403`, um cliente que recebe a recusa sabe que o identificador está certo e que o problema é a conta: o aplicativo usou o *token* de outra pessoa, ou o usuário confundiu reservas. Com `404`, os dois casos são idênticos, e o diagnóstico de um erro legítimo passa por um chamado ao suporte, que vai olhar o banco para descobrir o que a resposta escondeu.

**c) Em `verificarPropriedade`, no serviço, e em todo o catálogo que cita a RN08.**

O método passaria a lançar a mesma `RecursoNaoEncontradoException` da reserva inexistente, **com o mesmo texto**: "Reserva 42 não encontrada.". Uma mensagem diferente desfaria o disfarce. Junto mudariam:

- o `Problema` `RESERVA_DE_OUTRO_USUARIO` e o tipo `reserva-de-outro-usuario`, que deixariam de ser usados;
- as respostas documentadas das três rotas que hoje anunciam `403` com a RN08, e o instantâneo do contrato do Capítulo 14, que falharia, como deve;
- a matriz de permissões e o desfecho da RN08 no Capítulo 2, que diz `403`;
- os testes que esperam `403`.

A ordem de verificação continua a mesma, existência antes da propriedade; só a resposta à segunda passa a imitar a primeira.

**d) Onde a existência é, ela própria, um segredo.**

Em sistemas abertos ao público, ou em que saber que um registro existe já revela algo, como consultas médicas, processos ou repositórios privados, o `404` é a resposta certa, e várias plataformas conhecidas a adotam. Em um sistema interno de salas, em que a agenda de cada sala já mostra a ocupação a todos os usuários autenticados, esconder a existência de uma reserva protege pouco e custa diagnóstico. Eu adotaria a sugestão junto com outra mudança: identificadores não sequenciais, que eliminam a contagem do item a sem esconder nada de quem tem direito.

### Pergunta 4 — O portal da empresa

**a) O provedor de identidade externo.**

É o cenário em que a Seção 10.4 diz que ele brilha: vários sistemas, um cadastro de pessoas, um *login* e o segundo fator resolvidos em um lugar, por especialistas.

**b) A metade que trata de senhas e de emitir *tokens*.**

Saem a rota de *login* e a de registro, a coluna `senha_hash`, o BCrypt e o limite de 72 *bytes*, a emissão de *tokens* e o segredo do HS256, que dá lugar à chave pública do provedor. A V5 deixa de criar o administrador com senha. O limite de tentativas de *login* do Capítulo 16 também vai para o provedor. Ficam o filtro, que passa a conferir *tokens* de outro emissor, a autorização por papel na borda, a RN08 no serviço e o `Solicitante`. O sistema deixa de guardar senhas, o que é um ganho por si só.

**c) A conta passa a morar fora, e a RN12 precisa de uma escolha.**

O "ativo" que hoje o filtro lê no banco passaria a ser decidido no provedor, e a API só saberia de uma desativação quando o *token* expirasse. As escolhas:

- **manter uma conta local**, ligada ao identificador do provedor, com o estado e o papel no sistema, e continuar consultando-a a cada requisição. A desativação **no sistema** continua imediata; a desativação **na empresa** precisa chegar até aqui por sincronização;
- **consultar o provedor a cada requisição** (introspecção do *token*), imediato, ao preço de latência e de depender do provedor estar no ar;
- **encurtar a validade dos *tokens*** para poucos minutos, o que diminui a janela sem fechá-la;
- **receber avisos do provedor** quando uma conta é desativada, e desativá-la localmente na hora.

A primeira, combinada com a última, preserva a RN12 com o desenho que o sistema já tem.

**d) Que é hora de revisitar.**

A primeira cláusula do "Quando revisitar" do ADR-008 é "a empresa adotar um provedor de identidade". O anúncio a aciona: a decisão tomada para um sistema sozinho passa a ter outro contexto, e um ADR novo registraria a troca e o que foi feito da RN12.

### Próximos Passos de Evolução

- ***Tokens* curtos com renovação.** Quinze minutos de validade e um segundo *token*, de vida longa, guardado e revogável no servidor, diminuem o estrago de um *token* roubado de uma conta ativa.
- **Assinatura com par de chaves.** Com RS256 ou EdDSA, só o sistema assina, com a chave privada, e outros serviços conferem com a pública, sem poder emitir. É a segunda cláusula do "Quando revisitar" do ADR-008.
- **Rotação do segredo com duas chaves.** O sistema assina com a nova e aceita as duas por um período, identificadas por um campo `kid` no cabeçalho do *token*. A troca deixa de desconectar todo mundo (Capítulo 16).
- **Argon2id no lugar do BCrypt.** É a primeira recomendação atual da OWASP para guardar senhas: além de tempo, cada cálculo exige memória (no mínimo 19 MiB, pela recomendação), o que encarece o ataque com placas de vídeo. A troca pode ser gradual: um `DelegatingPasswordEncoder` grava os *hashes* novos em Argon2id e continua conferindo os BCrypt antigos, e um `UserDetailsPasswordService`, entregue ao `DaoAuthenticationProvider` do `SecurityConfig`, regrava cada senha no próximo *login* bem-sucedido, o único momento em que o sistema volta a ver a senha de quem já tem conta. Custa três coisas: a dependência do Bouncy Castle; uma migration que alargue a coluna `senha_hash`, porque a cadeia nova, com o prefixo `{argon2@SpringSecurity_v5_8}`, passa dos 100 caracteres da V1; e a memória de cada cálculo, que sai do mesmo *heap* dimensionado no Capítulo 16, multiplicada pelos *logins* simultâneos que o limite do nginx deixa passar.
- **Promoção a administrador e troca de senha**, as rotas que a v1 deixou de fora. A promoção é a rota de maior risco do sistema e pede, no mínimo, a confirmação por um segundo administrador e o registro de quem promoveu quem.
