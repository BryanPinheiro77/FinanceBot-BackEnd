# Back-end do bot Telegram

## Responsabilidade

O módulo `financebot-telegram-bot/` é um serviço Java 21 separado. Ele recebe mensagens do Telegram, interpreta intenções, mantém contexto de conversa e chama a API FinanceBot. As regras financeiras devem permanecer na API.

## Execução

```bash
cd financebot-telegram-bot
./mvnw spring-boot:run
```

O serviço usa a porta `8081` e precisa de `TELEGRAM_BOT_TOKEN`, `FINANCEBOT_API_URL` e acesso
ao mesmo RabbitMQ usado pela API. O armazenamento de contexto pode ser `memory` ou Redis,
conforme `TELEGRAM_STATE_STORE`.

O endpoint técnico `GET /actuator/health` é usado pelo deploy para confirmar que o processo iniciou. Ele não expõe detalhes das dependências (`show-details=never`).

## Identidade e vínculo pessoal

O bot processa texto e mídia somente em chats privados, com remetente humano cujo
ID corresponde ao ID do chat. Mensagens de grupos, supergrupos, canais, remetentes
ausentes, bots ou identidades incoerentes são ignoradas antes de qualquer handler,
consulta financeira, download ou resposta. Não envie códigos de vínculo em grupos.

A confirmação mantém `POST /users/telegram/confirm-link`, mas exige o token interno
do bot. O ID vem do remetente do update recebido pelo long polling autenticado no
Telegram; clientes web não devem enviar IDs para essa rota. O código expira em dez
minutos e é consumido uma única vez sob bloqueio transacional, inclusive diante de
confirmações concorrentes. IDs não positivos são rejeitados no DTO e no serviço.
A confirmação usa a [cota de autenticação específica](security/auth-rate-limiting.md).

A #243 acrescenta revalidação versionada dos lembretes. A #244 autoriza mídia antes
do download e adiciona cotas, orçamento reservado e concorrência em Redis.
[Contrato, configuração e implantação](security/security-issues-follow-up.md).

## Interpretação de mensagens

`TelegramIntentService` funciona como fachada e normaliza a mensagem antes de delegar para parsers especializados:

- `TelegramQueryParser`: consultas financeiras, análises e parcelamentos;
- `TelegramTransactionParser`: despesas, receitas e parcelamentos.

Os parsers preservam a ordem das regras existentes. A extração de valores, datas, contas e categorias continua centralizada no serviço durante esta etapa incremental; a issue #96 poderá aprofundar essa separação.

## Fluxo principal

```text
Mensagem Telegram
        ↓
Bot / handlers / interpretação
        ↓
Cliente HTTP da API
        ↓
Regra financeira e persistência na API
        ↓
Resposta formatada para o Telegram
```

## Entrega de lembretes

```text
API ──publica──> exchange financebot.notifications
                         ↓ notification.reminder.telegram
                fila financebot.notifications.telegram
                         ↓
                consumer do bot ──> Telegram
                         ↓
                confirmação HTTP na API
```

O consumer recebe uma mensagem por lembrete com versão do vínculo, autoriza destino
e versão na API e envia somente o conteúdo atual retornado por essa autorização. Quando o envio falha, a reserva é
liberada na API para que o scheduler publique novamente. Mensagens duplicadas ou antigas que já
não correspondem ao estado atual são ignoradas antes do envio. Mensagens inválidas são descartadas
com log técnico, sem registrar descrição financeira ou identificador do Telegram.

## Cuidados

- Não duplicar cálculo financeiro no bot.
- Não colocar token do Telegram no código ou em logs.
- Mudanças nos endpoints da API devem ser refletidas em `FinanceBotApiClient` e seus testes.
- Alterações no formato das mensagens devem ter testes dos handlers/formatters.
- O bot pode usar Redis para preservar contexto entre reinícios; em `memory`, esse contexto é perdido ao reiniciar.

## Confirmação idempotente

O bot envia `Idempotency-Key` nas criações simples e parceladas. Cada pendência
tem uma chave estável por 15 minutos; uma falha de comunicação mantém a mesma
chave e o conteúdo para a próxima confirmação. Após iniciar uma tentativa,
edição e substituição ficam bloqueadas até confirmação ou cancelamento explícito.
Cancelar não desfaz um lançamento já gravado: confira os registros antes de recriar.

`TELEGRAM_STATE_STORE=redis` persiste também as confirmações pendentes e permite
retomar a mesma operação após reiniciar o bot, enquanto o estado existir no Redis.
O modo `memory` perde essas pendências ao reiniciar. Redis indisponível não deve
ser contornado criando outra chave ou usando memória automaticamente.

Veja [contrato, retenção e limites de idempotência](transaction-idempotency.md#confirmações-do-telegram).

## Validação local das correções #241 e #242

Em 26/11/2026, `./mvnw -o clean verify` passou na API com 590 testes e no módulo
do bot com 206 testes, sem falhas, erros ou skips. As execuções usaram Docker local
via Colima, configurado conforme [Desenvolvimento local](development.md#testes-e-qualidade).
A primeira tentativa das suítes completas falhou por socket Docker inativo; ambas
passaram após apontar o Testcontainers para o socket correto.

Os testes novos cobrem rejeição de grupos e remetentes inválidos antes dos handlers,
transporte do token pelo cliente do bot, confirmação sem token, expiração, replay
sequencial e concorrente, IDs não positivos, cota excedida e falha do contador.
O teste novo de concorrência do vínculo usa H2; as integrações existentes também
validaram PostgreSQL, Redis e RabbitMQ em containers isolados. Não houve teste ou
implantação no servidor remoto, nem chamada real ao Telegram.
