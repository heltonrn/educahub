# EducaHub

O EducaHub é um ambiente web de aprendizagem para professores e alunos. Ele reúne, em um só lugar, as turmas, os materiais
de aula, os simulados e a conversa entre a turma.

**Projeto educativo, com código disponível e gratuito para uso não comercial.** Idealizado por Hélton Nunes, titular dos
direitos autorais. Veja a seção [Licença](#licença).

## Finalidade Educativa

Este projeto existe para ensinar. A ideia é que estudantes de tecnologia baixem o código, acompanhem a evolução, avaliem como
ele foi estruturado e, principalmente, percebam a importância das **regras de negócio** em um sistema.

O EducaHub não é um produto pronto nem está à venda. Ele é oferecido como está, sem garantia e sem compromisso de suporte.

Se você está estudando, comece por [Para Estudantes: Aprenda com as Regras de Negócio](#para-estudantes-aprenda-com-as-regras-de-negócio).

## Uso de Inteligência Artificial

Este projeto foi desenvolvido com o apoio de ferramentas de inteligência artificial, usadas para agilizar o trabalho:
escrever código, testes e documentação.

As decisões são do autor. Foi ele quem definiu os requisitos e as regras de negócio, escolheu entre as alternativas
propostas, autorizou cada etapa, executou os testes e avaliou o resultado nas telas.

Para quem está estudando, fica o recado: a IA acelera a escrita, mas não substitui o entendimento. Quem não sabe explicar
a regra não consegue pedir o código certo nem perceber quando ele veio errado. Por isso este material insiste nas regras
de negócio e nos testes. Código gerado por IA pode conter erros e precisa ser lido, testado e questionado como qualquer
outro.

## Para Quem É

| Perfil | O que faz |
| --- | --- |
| **Professor** | Cria turmas, publica materiais, monta simulados e acompanha o desempenho dos alunos |
| **Assistente** | Ajuda o professor a conduzir uma turma específica |
| **Aluno** | Acessa os materiais, responde aos simulados e participa do fórum |
| **Administrador** | Convida professores, gerencia usuários e cuida do banco geral de questões |

A mesma pessoa pode ter mais de um perfil, por exemplo professor em uma turma e assistente em outra, e alternar entre eles.

## Funcionalidades

- **Turmas:** turmas regulares, com aprovação de cada aluno, e complementares, com entrada imediata. O ingresso é por link
  ou convite por e-mail; não há cadastro aberto.
- **Conteúdo:** tópicos com arquivos (PDF, Word, Excel, PowerPoint e imagens), vídeos do YouTube, links e textos, em rascunho
  ou publicados.
- **Simulados:** questões de múltipla escolha, escolhidas uma a uma ou sorteadas por categoria e dificuldade, com nota e
  justificativas ao final.
- **Banco de questões:** cada professor tem o seu, e há um banco geral, alimentado por curadoria do administrador.
- **Fórum e comunicados:** discussões por turma, comentários, denúncias e moderação.
- **Notificações:** avisos no sistema e por e-mail, conforme a preferência de cada turma.
- **Desempenho:** acompanhamento da turma em tela e exportação em CSV.
- **Perfil:** dados profissionais e acadêmicos, tecnologias que a pessoa conhece e um cartão de apresentação.

## Telas

As telas abaixo usam dados fictícios. Clique em uma imagem para ampliar.

| Dashboard do Professor | Materiais das Turmas |
| --- | --- |
| [![Dashboard do professor, com turmas, pendências e atividades recentes](docs/telas/dashboard-professor.png)](docs/telas/dashboard-professor.png) | [![Lista dos materiais mais recentes das turmas](docs/telas/materiais.png)](docs/telas/materiais.png) |

| Resultado do Simulado | Discussão no Fórum |
| --- | --- |
| [![Resultado de um simulado, com nota, respostas e justificativas](docs/telas/resultado-simulado.png)](docs/telas/resultado-simulado.png) | [![Discussão no fórum da turma, com comentários e respostas](docs/telas/forum.png)](docs/telas/forum.png) |

## Para Estudantes: Aprenda com as Regras de Negócio

Regra de negócio é uma decisão sobre **como o sistema deve se comportar** para atender às pessoas que o usam. "Salvar a
matrícula no banco" é técnica. "O aluno só entra na turma regular depois que a equipe aprova" é regra de negócio.

A tecnologia pode mudar, e a regra continua valendo. Por isso, antes de programar, vale perguntar: o que pode acontecer, quem
pode fazer, quando não pode e por quê?

Estas são as regras principais do EducaHub, na ordem em que o sistema é usado:

1. O administrador convida o professor.
2. O professor cria as suas turmas.
3. O professor convida os alunos, e a matrícula segue a regra do tipo da turma.
4. O professor pode escolher um aluno como assistente.
5. O aluno vê o que foi publicado para a turma.

Veja cada uma com mais calma. Tente responder à pergunta antes de abrir o código.

### 1. O Administrador Convida o Professor

- **A regra:** ninguém cria uma conta sozinho. Para ter um novo professor, o administrador envia um convite por e-mail, que vale
  7 dias e só pode ser usado uma vez.
- **Por que existe:** quem é professor cria turmas e tem acesso a dados de alunos. Por isso, alguém de confiança precisa autorizar.
- **Onde está:** método `convidarProfessor`, em [ConviteService](src/main/java/volvet/educahub/identidade/convite/ConviteService.java).
- **Para pensar:** o que poderia acontecer se qualquer pessoa pudesse se cadastrar como professor?

### 2. O Professor Cria as Suas Turmas

- **A regra:** quem cria a turma é o responsável por ela. Outro professor não pode ver nem alterar essa turma, a menos que seja assistente
  dela.
- **Por que existe:** cada turma tem alunos, notas e conversas que dizem respeito só a quem participa dela.
- **Onde está:** métodos `criar` e `daEquipe`, em [TurmaService](src/main/java/volvet/educahub/turma/TurmaService.java).
- **Para pensar:** basta esconder o botão na tela para impedir o acesso de outro professor? Por que a conferência também é feita no
  serviço?

### 3. O Professor Convida os Alunos

- **A regra:** o aluno chega por convite ou pelo link da turma. Na turma regular, ele só entra depois da aprovação. Na turma
  complementar, entra na hora.
- **Por que existe:** a turma regular representa uma disciplina, e o professor precisa conferir quem faz parte dela. A complementar é
  um reforço opcional, e a aprovação só atrapalharia.
- **Onde está:** método `solicitar`, em [MatriculaService](src/main/java/volvet/educahub/turma/MatriculaService.java).
- **Para pensar:** o link da turma pode ser repassado para qualquer pessoa. Como a aprovação protege a turma regular?

### 4. Um Aluno Pode Ser Assistente

- **A regra:** o professor responsável pode escolher um aluno da turma como assistente, e ele continua sendo aluno. O assistente ajuda com
  conteúdo, simulados e matrículas, mas não edita os dados da turma, não a encerra e não escolhe outros assistentes.
- **Por que existe:** o professor divide o trabalho sem abrir mão da responsabilidade pela turma.
- **Onde está:** método `promover`, em [AssistenteService](src/main/java/volvet/educahub/turma/AssistenteService.java).
- **Para pensar:** ser assistente vale para uma turma, e não para o sistema inteiro. Que problema haveria se valesse para todas?

### 5. O Aluno Só Vê o Que Foi Publicado

- **A regra:** o material pode ficar em rascunho. O aluno só o vê quando o material e o tópico em que ele está foram publicados.
- **Por que existe:** o professor prepara a aula com calma, e o aluno não recebe conteúdo pela metade.
- **Onde está:** método `arquivoParaBaixar`, em [ConteudoService](src/main/java/volvet/educahub/conteudo/ConteudoService.java).
- **Para pensar:** e se o aluno descobrir o endereço de um arquivo que ainda é rascunho? Veja o que o sistema responde.

### Como Estudar uma Regra no Código

1. Escreva a regra em uma frase, sem termos técnicos.
2. Encontre a classe `Service` responsável. É nela que fica a maior parte das regras, e não na tela.
3. Procure por `RegraNegocioException`: cada uma marca algo que o sistema não permite, com a mensagem mostrada ao usuário.
4. Leia os testes. Os nomes já contam a regra, como `alunoPromovidoGanhaPerfilDeAssistenteMasNaoCriaTurma`, em
   [AssistenteComplementarTest](src/test/java/volvet/educahub/turma/AssistenteComplementarTest.java).
5. Mude a regra na sua cópia, rode os testes e veja o que quebra. Depois, explique por que quebrou.

## Tecnologias

Java 25, Spring Boot 4.2, Spring Security, Thymeleaf, PostgreSQL e Flyway.

## Dados Fictícios e Privacidade

Todos os nomes, e-mails, turmas e notas da massa de dados e das telas deste repositório são fictícios. Qualquer semelhança com
pessoas reais é coincidência.

Se você instalar o EducaHub e cadastrar pessoas reais, será responsável pelo tratamento desses dados, conforme a LGPD
(Lei nº 13.709/2018).

## Licença

O EducaHub é distribuído sob a [PolyForm Noncommercial License 1.0.0](LICENSE). Em resumo:

| Pode | Não pode |
| --- | --- |
| Estudar, usar e modificar o código para fins não comerciais | Vender o EducaHub ou usá-lo com finalidade comercial |
| Usar em instituições de ensino, em projetos pessoais, em organizações beneficentes e em órgãos públicos | Repassar o código sem os termos da licença e o aviso de direitos autorais abaixo |
| Distribuir cópias, modificadas ou não, para fins não comerciais | |

O software é fornecido como está, sem garantias. Este resumo só ajuda na leitura: o que vale é o texto do arquivo
[LICENSE](LICENSE), em inglês. A finalidade do projeto é educativa, e a licença também permite os outros usos não
comerciais da tabela.

Hélton Nunes é o titular dos direitos autorais do EducaHub. O projeto não está à venda, e qualquer uso comercial depende de
autorização do autor, pelo GitHub: [heltonrn](https://github.com/heltonrn).

Required Notice: Copyright 2026 Hélton Nunes (https://github.com/heltonrn/educahub)

Os ícones são do [Lucide](https://lucide.dev), sob a licença ISC, e seguem os termos dela. As bibliotecas usadas pelo projeto também
mantêm as próprias licenças.

## Documentação Técnica

### Pré-requisitos

- JDK 25
- PostgreSQL local (sem Docker), porta 5432
- Maven: use o wrapper (`mvnw` / `mvnw.cmd`)

### Primeira vez

1. Crie o usuário e os bancos (uma vez só), como superusuário do PostgreSQL:

   ```
   psql -U postgres -f docs/db/criar-bancos-locais.sql
   ```

   Isso cria o usuário `educahub` (senha `educahub`) e os bancos `educahub` (dev) e `educahub_test` (testes).

2. Opcional: copie `application-local.properties.example` para `application-local.properties` e ajuste.
   Esse arquivo fica fora do Git e é o lugar de senhas da sua máquina.

### Rodar

```
mvnw spring-boot:run
```

O perfil padrão é `dev`. No Eclipse, rode `EducahubApplication` normalmente.

- **Primeiro acesso:** defina `educahub.admin.email` no `application-local.properties` e suba a aplicação.
  Enquanto não existe nenhum ADMIN, esse e-mail recebe um convite. No dev, com o e-mail desligado, o link aparece
  no log (`[DEV] E-mail desligado. Link para ...`). Abra o link, defina nome e senha e entre.
- Para ver também o painel do professor, convide o seu próprio e-mail em **Convites de Professores**: como a conta
  já existe, o papel PROFESSOR é acrescentado na hora.
- Links de convite e de redefinição de senha também aparecem no log do dev quando o e-mail está desligado.
- **Dados fictícios:** no perfil dev, um banco recém-criado já nasce com professores, alunos, turmas e conteúdo de exemplo.
  Entre com `prof.marina.costa@educahub.local`, senha `educahub`. Produção e testes não carregam esses dados.
- Teste de e-mail: http://localhost:8080/dev/email-teste (só com `educahub.dev.ferramentas=true`, ligado no perfil dev).
  No dev o envio vem desligado (`educahub.email.habilitado=false`): a tentativa vai para o log e para a tabela
  `registro_envio_email` como `DESABILITADO`. Para enviar de verdade, no `application-local.properties`:
  `educahub.email.habilitado=true` e `spring.mail.password=<senha>`.

### Testes

```
mvnw verify
```

Os testes usam o banco `educahub_test`, que o Flyway **apaga e recria** a cada execução. O SMTP dos testes é o GreenMail (em memória).

### Perfis e configuração

| Perfil | Uso |
| --- | --- |
| `dev` (padrão) | PostgreSQL local, Thymeleaf sem cache, e-mail desligado, tela de teste de e-mail, links de convite/senha no log |
| `test` | banco `educahub_test`, GreenMail |
| `prod` | tudo por variável de ambiente, cookie `Secure`, e-mail ligado |

Variáveis de ambiente aceitas: `EDUCAHUB_DB_URL`, `EDUCAHUB_DB_USUARIO`, `EDUCAHUB_DB_SENHA`, `EDUCAHUB_ADMIN_EMAIL`,
`EDUCAHUB_URL_PUBLICA`, `EDUCAHUB_MAIL_HABILITADO`, `EDUCAHUB_MAIL_REMETENTE`, `EDUCAHUB_MAIL_NOME_REMETENTE`,
`EDUCAHUB_MAIL_HOST`, `EDUCAHUB_MAIL_PORTA`, `EDUCAHUB_MAIL_USUARIO`, `EDUCAHUB_MAIL_SENHA`, `EDUCAHUB_MAIL_SMTP_AUTH`,
`EDUCAHUB_MAIL_STARTTLS`, `EDUCAHUB_MAIL_STARTTLS_REQUIRED`, `EDUCAHUB_MAIL_SSL`.

**Nunca** coloque senha real no `application.properties`: ele vai para o Git.

### Produção

Implantação, variáveis de ambiente, backup, restauração e monitoramento: veja [docs/IMPLANTACAO.md](docs/IMPLANTACAO.md).

### Estrutura

```
volvet.educahub
├── compartilhado
│   ├── config      propriedades (educahub.*), URL pública, Clock, emailTaskExecutor
│   ├── auditoria   EntidadeAuditavel (criado/alterado por/em)
│   ├── seguranca   SecurityFilterChain, PasswordEncoder, "Lembrar de mim"
│   ├── email       EmailService no padrão Hub/CheckADV (SMTP, renderizador, registro de envio)
│   └── excecao     RegraNegocioException (mensagem pronta para a tela)
├── identidade      usuário, login, convites, redefinição de senha, meu perfil, situação da conta, e-mails de identidade
├── navegacao       login, dashboards por perfil, seletor "Visualizando como", dados do layout
├── turma           turmas, matrículas, links, assistentes, bloqueios
├── conteudo        tópicos, materiais, arquivos e armazenamento
├── simulado        categorias, banco de questões (do professor e geral), curadoria, simulados e tentativas
├── forum           discussões, comunicados, comentários, denúncias e moderação
├── notificacao     sino, caixa de notificações e e-mails de aviso das turmas
├── perfil          perfil do usuário, catálogo de tecnologias, cartão e perfil da turma
├── relatorio       desempenho da turma (tela e CSV)
└── dev             utilidades só do perfil dev
```

Migrações em `src/main/resources/db/migration` (`V{n}__descricao.sql`). Migração aplicada nunca é editada.

### Como enviar e-mail numa funcionalidade (padrão Hub/CheckADV)

1. A funcionalidade publica um evento depois de gravar (ex.: `ConviteEnviadoEvent`).
2. Um listener com `@Async("emailTaskExecutor")` + `@TransactionalEventListener` monta a `MensagemEmail`
   (texto + HTML via `RenderizadorEmail`, template em `templates/email/` usando `email/layout :: layout(titulo, conteudo)`).
3. Chama `EmailService.enviar(mensagem)` dentro de try/catch, registrando no log o resultado ou a falha.

Nada é enviado se a gravação for desfeita. Cada tentativa fica em `registro_envio_email`, sem o corpo do e-mail.
