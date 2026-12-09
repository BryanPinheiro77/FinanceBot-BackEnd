# Correções de segurança #241–#247

## Escopo e estado

As correções abaixo são propostas para `develop`; merge e implantação em produção
são etapas separadas. Em 09/12/2026 houve inspeção autorizada, sem deploy, de uma
instalação Linux; o alcance e as pendências estão registrados ao final.

| Issue | Entrega no código | Validação operacional pendente |
|---|---|---|
| #241 | Entrada pessoal somente de chats privados com remetente humano coerente | Identificar eventuais vínculos antigos de grupos; não há remoção automática |
| #242 | Confirmação autenticada pelo bot, cota em Redis e código de uso único | Conferir token compartilhado na implantação |
| #243 | Versão do vínculo e autorização com destino/conteúdo atuais antes do envio | Implantação coordenada de API e bot, migration V19 |
| #245 | Máximo de 360 parcelas e recursos validados antes da expansão | Consumidores precisam tratar HTTP 400 para entradas fora do limite |
| #244 | Vínculo antes do download, cotas, orçamento reservado, concorrência e prazo | Configurar limites e custo conservador conforme o provedor usado |
| #247 | Limitador atual já existe; testes locais verificam seu comportamento | Inspeção passiva da instalação realizada; validar demais instalações e comportamento operacional em ambiente isolado |
| #246 | Correções de build já existem na versão atual | Imagens e armazenamento histórico inspecionados; tratamento dos achados acompanhado em registro privado |

Nenhuma issue operacional deve ser encerrada somente com a inspeção do repositório.
Não houve comprovação de exploração ou acesso indevido por terceiros. Evidências
operacionais sensíveis devem permanecer privadas.

## Lembretes e versão do vínculo (#243)

A migration V19 acrescenta `users.telegram_link_version`, inicialmente zero.
Desvincular pelo bot ou pela API incrementa a versão; conectar ou trocar o destino
também incrementa. Assim, desconectar e reconectar o mesmo Telegram não reautoriza
um evento produzido antes da revogação. As mutações de vínculo bloqueiam a linha
do usuário; atualizações de perfil persistem somente campos alterados, evitando
que um perfil carregado antes da revogação restaure os campos de vínculo.

Eventos novos carregam ID, data, destino e versão do vínculo. O campo legado de
descrição fica nulo: o bot carrega o conteúdo atual somente pela autorização
`GET /telegram/reminders/{id}/delivery`, com `reminderDate`, `telegramId` e
`telegramLinkVersion`. A rota exige o token interno, retorna o DTO atual quando
válido e `204` quando não autorizado. Data, reserva, estado ativo, envio anterior,
destino e versão são reavaliados na API.

A rota antiga `/deliverable` retorna `false`. Eventos sem versão são descartados.
Reservas antigas podem ser retomadas pelo scheduler após cinco minutos e gerar
um novo evento. Não é necessário apagar filas. Interromper o consumo do bot,
implantar a API com V19 e depois o bot atualizado evita consumo pelo contrato
antigo durante a troca. Esta é uma orientação para a futura janela autorizada,
não uma execução de deploy. Não editar ou remover a migration para reverter código.

A autorização é uma verificação imediatamente anterior ao envio. Ela não pode
recolher uma mensagem já entregue ao Telegram nem tornar atômicas uma operação
no banco e uma entrega externa. Uma desvinculação concorrente após essa verificação
continua sujeita à janela entre autorização e envio.

## Limite de parcelas (#245)

O teto é 360, correspondente a até 30 anos de parcelas mensais. Aplica-se ao total
do plano, inclusive em importação de parcelas restantes. A fábrica de domínio
rejeita o excesso antes de qualquer laço, divisão ou alocação proporcional.
DTOs REST e Telegram aplicam o mesmo teto; as rotas Telegram validam os DTOs.
Os casos de uso validam conta e categoria antes da construção do plano.
Valores monetários continuam em `BigDecimal`, preservando os centavos.

## Processamento de mídia (#244)

PDF, imagem e áudio exigem conta vinculada antes de baixar ou chamar extractors.
Falhas na consulta da API ou no contador Redis negam processamento. Redis passa a
ser necessário para mídia mesmo quando o estado de conversa usa `memory`.

As regras são atômicas e compartilhadas entre instâncias. Os padrões são:

| Variável do bot | Padrão | Controle |
|---|---|---|
| `FINANCEBOT_MEDIA_USER_PER_MINUTE` | 5 | Admissões por Telegram em janela de 60 segundos |
| `FINANCEBOT_MEDIA_USER_PER_DAY` | 20 | Admissões por Telegram em janela de 24 horas |
| `FINANCEBOT_MEDIA_GLOBAL_PER_DAY` | 100 | Admissões globais em janela de 24 horas |
| `FINANCEBOT_MEDIA_MAX_CONCURRENT` | 2 | Reservas globais e trabalhadores por processo |
| `FINANCEBOT_MEDIA_TIMEOUT_SECONDS` | 30 | Prazo de espera pelo processamento, máximo 120 segundos |
| `FINANCEBOT_MEDIA_DAILY_BUDGET_CENTS` | 2000 | Orçamento reservado por janela de 24 horas |
| `FINANCEBOT_MEDIA_RESERVATION_CENTS` | 100 | Reserva conservadora por admissão, inclusive PDFs e falhas |

As janelas começam na primeira admissão, sem renovação a cada tentativa. Reservas
de custo e cotas não são reembolsadas; liberar um processamento devolve somente a
vaga de concorrência. As chaves usam hash do Telegram, expiram e compartilham a
mesma hash tag para execução atômica em Redis Cluster.

Orçamento e reserva usam centavos da mesma moeda definida pelo operador para o
provedor, sem conversão cambial automática. É um limite de **custo reservado**;
a aplicação não consulta a fatura nem mede o custo efetivo da resposta. O operador
deve configurar a reserva como teto conservador por chamada e manter um limite
de cobrança no provedor. Os padrões não são uma cotação de preços. Um orçamento
reservado não garante uma fatura máxima se o custo real exceder essa estimativa.

Não há fila de espera local: trabalhadores ocupados rejeitam novas tarefas.
Timeout pede interrupção; a vaga permanece reservada até a tarefa terminar,
inclusive para parsers que demorem a responder à interrupção. Após queda do
processo, o lease Redis expira em 15 minutos. Um trabalho que ignore interrupção
por mais que isso pode ultrapassar a duração do lease global, mas permanece
limitado pelo pool fixo do processo. Não se cria uma thread nova por tentativa.

PDFs mantêm limite de 10 MiB e passam a ter teto de 100 páginas e 100 mil caracteres
extraídos. Imagens mantêm 10 MiB, e áudios, 25 MiB. O prazo de processamento é
independente desses limites de arquivo. Cotas e timeout não constituem sandbox
para arquivos maliciosos; isolamento de parsers pode ser uma evolução posterior.

## Validação das instalações antigas (#247 e #246)

Quando houver acesso autorizado ao host, registrar de forma privada:

1. SHA e versão usados pela API e pelo bot; comparar com a release efetivamente instalada.
2. Se alguma instalação usa a branch histórica `front`; o nome da branch não é
   prova de quais arquivos entraram em uma imagem antiga.
3. Na #247, verificar aplicação/proxy, configuração efetiva, Redis compartilhado,
   rejeição controlada de excesso e falha fechada. Usar ambiente de teste ou janela
   autorizada; não executar força bruta contra contas reais.
4. Por último, na #246, inspecionar imagens, camadas e caches sem imprimir valores
   secretos. Registrar somente presença/ausência e artefatos afetados.
5. Se houver credenciais incorporadas, preparar rotação e retirada dos artefatos
   afetados para autorização específica. Rebuild posterior não remove credenciais
   das camadas antigas.

SSH não exige internet pública quando cliente e host têm caminho por rede local.
Acesso por VPN/Tailscale depende de conectividade apropriada. Uma inspeção local
no servidor também pode produzir evidência sanitizada; não enviar `.env`, dumps
ou imagens potencialmente contendo segredos para o repositório.

## Validação em 09/12/2026

Os dois módulos passaram em `./mvnw clean verify`, com Docker local via Colima:
601 testes da API e 224 do bot, sem falhas, erros ou skips. A migration V19 foi
aplicada em PostgreSQL descartável pelas suítes de integração. O teste de
revogação também cobre troca de destino, reconexão ao mesmo Telegram e atualização
concorrente de perfil. O bot não envia o conteúdo antigo quando a autorização
falha ou retorna sem conteúdo.

Os limites de parcelas foram verificados nos contratos REST e Telegram e no
domínio, incluindo valores extremos. Mídia teve testes com Redis real para cotas,
concorrência e recuperação de lease expirado sem reembolso do orçamento, além
de rejeição de PDFs com excesso de páginas ou texto extraído.

Na instalação inspecionada, o JAR da API contém os componentes do limitador de
autenticação, habilitado pela configuração examinada; o Redis configurado responde
ao teste de conexão. Isso é evidência passiva para a #247, não uma validação de
respostas `429`/`503` em produção. Esses comportamentos passaram nos testes locais
isolados. Não foram feitas tentativas repetidas de login, interrupção do Redis
nem inventário de outras instalações. A imagem não contém identificação Git
embutida; o SHA do checkout não comprova o SHA da imagem instalada.

Para a #246, foram examinadas todas as nove camadas de cada imagem atual da API
e do bot, sem arquivos `.env` encontrados. Essa conclusão não se estende aos
artefatos históricos de build. A inspeção do armazenamento histórico identificou
pendências cujo alcance e plano de tratamento ficam em registro privado, conforme
o playbook de incidentes. Rotação e remoção exigem autorização específica e
preservação da capacidade de recuperação. Não foram inspecionados
registries externos, arquivos exportados ou outros hosts.
