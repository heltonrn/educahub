# EducaHub — Guia de Implantação, Backup e Monitoramento

Este guia vale para qualquer servidor. A hospedagem ainda não foi escolhida. Os exemplos usam Linux com systemd
e um proxy reverso (nginx). No Windows Server os passos são os mesmos, mudando só o serviço (por exemplo, WinSW ou NSSM).

## 1. Pré-requisitos do servidor

- JDK 25 (só o runtime já basta).
- PostgreSQL 16 ou mais novo, com o banco e o usuário da aplicação criados (ver `docs/db/criar-bancos-locais.sql`,
  trocando a senha). O banco `educahub_test` **não** é criado em produção.
- Proxy reverso com HTTPS (o cookie de sessão é `Secure` no perfil `prod`).
- Uma pasta para os arquivos dos materiais, fora da pasta da aplicação (ex.: `/var/lib/educahub/arquivos`).
- Conta SMTP para o remetente (padrão: `naoresponda@volvet.com.br`).

## 2. Gerar o pacote

```
mvnw clean verify
```

O `verify` roda todos os testes (precisa do banco `educahub_test` na máquina de build). O pacote fica em
`target/educahub-<versão>.jar`.

## 3. Variáveis de ambiente (perfil `prod`)

| Variável | Para quê | Exemplo |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | Liga o perfil de produção | `prod` |
| `EDUCAHUB_DB_URL` | Banco | `jdbc:postgresql://localhost:5432/educahub` |
| `EDUCAHUB_DB_USUARIO` / `EDUCAHUB_DB_SENHA` | Credenciais do banco | `educahub` / (segredo) |
| `EDUCAHUB_URL_PUBLICA` | Base dos links dos e-mails | `https://educahub.exemplo.com.br` |
| `EDUCAHUB_ARQUIVOS_DIR` | Pasta dos arquivos dos materiais | `/var/lib/educahub/arquivos` |
| `EDUCAHUB_ADMIN_EMAIL` | Primeiro ADMIN (recebe convite enquanto não houver ADMIN) | `voce@exemplo.com` |
| `EDUCAHUB_MAIL_SENHA` | Senha do SMTP (as demais `EDUCAHUB_MAIL_*` têm padrão) | (segredo) |

Segredos ficam só no ambiente do serviço (ou num arquivo de ambiente com permissão restrita), nunca no Git.

## 4. Serviço (systemd)

`/etc/educahub/educahub.env` (dono root, permissão 600) com as variáveis acima, e
`/etc/systemd/system/educahub.service`:

```
[Unit]
Description=EducaHub
After=network.target postgresql.service

[Service]
User=educahub
WorkingDirectory=/opt/educahub
EnvironmentFile=/etc/educahub/educahub.env
ExecStart=/usr/bin/java -Xms256m -Xmx768m -jar /opt/educahub/educahub.jar
SuccessExitStatus=143
Restart=on-failure

[Install]
WantedBy=multi-user.target
```

`systemctl enable --now educahub`. Os logs ficam no journal (`journalctl -u educahub -f`).

## 5. Proxy reverso (nginx)

```
server {
    listen 443 ssl;
    server_name educahub.exemplo.com.br;
    # certificados (ex.: Let's Encrypt)
    client_max_body_size 55m;   # teto técnico de upload (50 MB) + folga

    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

O perfil `prod` já usa `server.forward-headers-strategy=framework`, então os links e redirecionamentos saem com `https`.

## 6. Atualizar a versão

1. Faça o backup (seção 7).
2. Pare o serviço, troque o `.jar` e suba de novo.
3. O Flyway aplica as migrações novas na subida. Migração aplicada nunca é editada; se uma falhar, o serviço não sobe:
   restaure o backup e corrija antes de tentar de novo.

## 7. Backup

Duas coisas precisam de backup, **sempre juntas**: o banco e a pasta de arquivos.

Exemplo diário (cron às 2h), guardando 14 dias:

```
#!/bin/sh
set -e
DIA=$(date +%F)
DESTINO=/var/backups/educahub
mkdir -p "$DESTINO"
pg_dump -Fc -U educahub educahub > "$DESTINO/banco-$DIA.dump"
tar -czf "$DESTINO/arquivos-$DIA.tar.gz" -C /var/lib/educahub arquivos
find "$DESTINO" -type f -mtime +14 -delete
```

Copie a pasta de backup para outro lugar (outro servidor ou armazenamento em nuvem). Backup que fica só no mesmo disco
não protege contra perda do disco.

**Restaurar** (com o serviço parado):

```
pg_restore --clean --if-exists -U educahub -d educahub banco-AAAA-MM-DD.dump
tar -xzf arquivos-AAAA-MM-DD.tar.gz -C /var/lib/educahub
```

Teste a restauração de tempos em tempos numa máquina separada.

## 8. Monitoramento

- **Saúde:** `GET /actuator/health` responde `{"status":"UP"}` quando a aplicação e o banco estão bem. É o único endpoint
  do Actuator exposto, sem detalhes. Aponte o monitor (UptimeRobot, Zabbix etc.) para ele.
- **E-mails:** o ADMIN vê cada envio em **Registro de E-mails**, com as falhas destacadas.
- **Logs:** o envio de e-mail registra destinatário mascarado, assunto e erro; nunca o corpo nem senhas.

## 9. Checklist de segurança antes de abrir para os usuários

- [ ] HTTPS ativo e HTTP redirecionando para HTTPS.
- [ ] `SPRING_PROFILES_ACTIVE=prod` (desliga as ferramentas de dev e liga o cookie `Secure`).
- [ ] Senhas do banco e do SMTP só no ambiente do serviço.
- [ ] Porta 8080 fechada para fora (só o proxy acessa).
- [ ] PostgreSQL aceitando conexões só de `localhost` (ou da rede interna).
- [ ] Backup rodando e uma restauração testada.
- [ ] Primeiro ADMIN criado; depois disso, `EDUCAHUB_ADMIN_EMAIL` pode ficar vazio.
