# EducaHub

Ambiente web de aprendizagem. Java 25, Spring Boot 4.2, Thymeleaf, Spring Security, PostgreSQL, Flyway.

## Pré-requisitos

- JDK 25
- PostgreSQL local (sem Docker), porta 5432
- Maven: use o wrapper (`mvnw` / `mvnw.cmd`)

## Primeira vez

1. Crie o usuário e os bancos (uma vez só), como superusuário do PostgreSQL:

   ```
   psql -U postgres -f docs/db/criar-bancos-locais.sql
   ```

   Isso cria o usuário `educahub` (senha `educahub`) e os bancos `educahub` (dev) e `educahub_test` (testes).

2. Opcional: copie `application-local.properties.example` para `application-local.properties` e ajuste.
   Esse arquivo fica fora do Git e é o lugar de senhas da sua máquina.

## Rodar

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
- Teste de e-mail: http://localhost:8080/dev/email-teste (só com `educahub.dev.ferramentas=true`, ligado no perfil dev).
  No dev o envio vem desligado (`educahub.email.habilitado=false`): a tentativa vai para o log e para a tabela
  `registro_envio_email` como `DESABILITADO`. Para enviar de verdade, no `application-local.properties`:
  `educahub.email.habilitado=true` e `spring.mail.password=<senha>`.

## Testes

```
mvnw verify
```

Os testes usam o banco `educahub_test`, que o Flyway **apaga e recria** a cada execução. O SMTP dos testes é o GreenMail (em memória).

## Perfis e configuração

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

## Produção

Implantação, variáveis de ambiente, backup, restauração e monitoramento: veja [docs/IMPLANTACAO.md](docs/IMPLANTACAO.md).

## Estrutura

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
├── relatorio       desempenho da turma (tela e CSV)
└── dev             utilidades só do perfil dev
```

Migrações em `src/main/resources/db/migration` (`V{n}__descricao.sql`). Migração aplicada nunca é editada.

## Como enviar e-mail numa funcionalidade (padrão Hub/CheckADV)

1. A funcionalidade publica um evento depois de gravar (ex.: `ConviteEnviadoEvent`).
2. Um listener com `@Async("emailTaskExecutor")` + `@TransactionalEventListener` monta a `MensagemEmail`
   (texto + HTML via `RenderizadorEmail`, template em `templates/email/` usando `email/layout :: layout(titulo, conteudo)`).
3. Chama `EmailService.enviar(mensagem)` dentro de try/catch, registrando no log o resultado ou a falha.

Nada é enviado se a gravação for desfeita. Cada tentativa fica em `registro_envio_email`, sem o corpo do e-mail.
