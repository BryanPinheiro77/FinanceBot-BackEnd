# Deploy

## Modelo atual

O deploy é acionado por push na branch `main` pelo workflow `.github/workflows/deploy.yml`. Ele executa em um runner GitHub Actions `self-hosted` instalado no notebook remoto e roda Docker Compose para a API e para o bot.

O diretório do checkout deve ser configurado como variável privada no runner self-hosted. Ele não deve ser exposto neste repositório público.

## Pré-requisitos

As imagens Java usam JRE 21 e UID/GID `10001:10001`, com somente o JAR em `/app`.
O `.env` continua sendo configuração de runtime do Compose. Validar permissões
de eventuais mounts de escrita e o [contrato dos builds](security/container-builds.md)
antes da publicação.

As portas HTTP 8080/8081 e as portas de management são publicadas somente em
loopback. O proxy HTTPS do host deve apontar para `127.0.0.1:8080`, e o bot deve
usar o DNS interno da API na rede Docker. Consumidores por IP:porta do host
precisam migrar para a origem HTTPS antes da promoção.

- Tailscale conectado;
- runner self-hosted online;
- Docker e Docker Compose funcionando para o usuário do runner;
- repositório clonado no diretório privado configurado no runner;
- rede Docker externa `backend-network` criada;
- `.env` da API na raiz e `.env` do bot em `financebot-telegram-bot/`;
- `TELEGRAM_INTERNAL_TOKEN` com o mesmo valor nos dois `.env`, mantido em segredo;
- variáveis `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USER` e `RABBITMQ_PASSWORD`
  configuradas também no `.env` do bot;
- `FINANCEBOT_DATA_ENCRYPTION_KEY` configurada no `.env` da API como uma chave Base64
  de 32 bytes; ela não deve ser versionada nem compartilhada;
- `FINANCEBOT_DATA_ENCRYPTION_ACTIVE_KEY_ID`, `FINANCEBOT_DATA_ENCRYPTION_LEGACY_KEY_ID`
  e `FINANCEBOT_DATA_ENCRYPTION_PREVIOUS_KEYS` coerentes com o keyring documentado em
  [security/key-rotation.md](security/key-rotation.md);
- PostgreSQL, Redis e RabbitMQ acessíveis pelos hosts definidos nos `.env`.
- Redis configurado com `REDIS_USER` e `REDIS_PASSWORD`, sem porta pública;
- RabbitMQ configurado com usuário de aplicação, `RABBITMQ_VHOST` e permissões mínimas;
- backup criptografado e restauração verificada conforme [operations/backup-restore.md](operations/backup-restore.md).
- `OBSERVABILITY_BIND_ADDRESS` configurada com o IPv4 da Tailscale do servidor;
- `GRAFANA_ADMIN_USER` e `GRAFANA_ADMIN_PASSWORD` definidos no `.env` da raiz, com senha longa
  e exclusiva;

No GitHub, configure a variável de repositório `FINANCEBOT_DEPLOY_PATH` com o caminho do checkout no runner. O valor real deve ficar nas configurações privadas do repositório, não em YAML, documentação ou código.

Para receber notificação quando o deploy ou algum health check falhar, configure o secret `DEPLOY_FAILURE_WEBHOOK_URL` com um webhook privado compatível. Se o secret não existir, o workflow apenas registra que a notificação foi ignorada.

A confirmação do vínculo em `POST /users/telegram/confirm-link` exige
`X-Internal-Service-Token`, assim como `/telegram/**`. O bot existente já envia
esse header; confirme que `TELEGRAM_INTERNAL_TOKEN` está configurado com o mesmo
valor na API e no bot antes da implantação. Chamadas diretas de clientes web não
são autorizadas, mesmo com código válido ou JWT de usuário. O fluxo web deve gerar
o código autenticado e orientar sua confirmação no chat privado com o bot.

A confirmação tem cota própria em Redis, padrão de 30 tentativas por 60 segundos
por IP de origem. Como o bot concentra chamadas, usuários podem compartilhar essa
cota. Ajustes opcionais: `FINANCEBOT_AUTH_TELEGRAM_LINK_MAX_REQUESTS` e
`FINANCEBOT_AUTH_TELEGRAM_LINK_WINDOW_SECONDS`. Falha no contador retorna `503`;
cota excedida retorna `429`. A #243 acrescenta a migration V19 e exige atualização coordenada de API/bot,
conforme [acompanhamento de segurança](security/security-issues-follow-up.md). Grupos já vinculados não são
removidos automaticamente; sua existência no servidor permanece pendente de
verificação autorizada. A #243 invalida a autorização de eventos de
lembretes antigos pela versão do vínculo. A #244 exige Redis também para mídia;
revisar as cotas e o orçamento reservado antes da janela de implantação.

Criação inicial da rede:

```bash
docker network create backend-network
```

## Publicação

Idempotência de criação REST adiciona a migration V17 e snapshots cifrados com o
keyring existente. Nenhum secret novo é necessário. Confirme a política de retenção,
limpeza e preservação das chaves antigas em [Idempotência de criação REST](transaction-idempotency.md)
antes de promover essa mudança; variáveis opcionais seguem pelo `env_file` existente.

Login e cadastro passam a depender do contador Redis: falha de acesso retorna `503`.
Antes de promover a mudança de limites de autenticação, confirme disponibilidade,
permissão para executar scripts Redis e a topologia do proxy. Os valores padrão não
exigem novas variáveis; para ajustar cotas, janelas e proxies, consulte
[Limites de autenticação](security/auth-rate-limiting.md). O Compose carrega essas
variáveis opcionais pelo `env_file` existente.

1. Prepare a promoção conforme [Governança de releases](releases.md) e faça merge na `main` após revisão, CI e autorização.
2. Acompanhe o workflow no GitHub.
3. No servidor, confirme os containers com `docker compose -f compose.prod.yml ps` em cada módulo
   e `docker compose -f compose.observability.yml -f compose.observability.prod.yml ps`.
4. O workflow valida automaticamente a API, o bot, Prometheus, Grafana e Loki, tentando por até
   60 segundos cada. As portas da observabilidade ficam acessíveis somente pelo endereço da
   Tailscale configurado em `OBSERVABILITY_BIND_ADDRESS`.

## Rollback operacional

O rollback é manual e exige autorização. Identifique SHA/imagens anteriores saudáveis,
schema aplicado e compatibilidade dos dois módulos antes de escolher a ação. Voltar
uma imagem não desfaz migrations; API e bot precisam de reversão coordenada quando
seus contratos mudarem. Não executar `repair`, alterar migrations aplicadas ou
restaurar dados automaticamente para contornar a falha. Preserve o estado atual,
confirme backup/restauração e siga o [playbook de incidentes](operations/incident-playbook.md).
Os comandos de reversão devem ser definidos para o caso concreto e validados antes
que a versão seja novamente apresentada como saudável.

## Melhorias planejadas

- substituir `git pull` no servidor por checkout imutável do SHA do workflow;
- separar ambientes e usar aprovação para produção;
- avaliar armazenamento seguro de secrets.

## Ordem de atualização da idempotência Telegram

Ao publicar a #217, atualize a API antes do bot. A API antiga ignora o header e
não oferece deduplicação ao bot novo. Use `TELEGRAM_STATE_STORE=redis` para retomar
confirmações após reinícios; o modo `memory` não preserva esse estado. As pendências
anteriores guardadas só em memória não são migradas. O Redis precisa permitir os
scripts Lua de leitura, gravação com TTL e remoção condicional. Detalhes em
[Idempotência](transaction-idempotency.md#confirmações-do-telegram).
