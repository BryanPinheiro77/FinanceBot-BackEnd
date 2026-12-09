# Roadmap

O FinanceBot está em desenvolvimento inicial. O roadmap indica direção, não uma promessa de datas. Estado reconciliado em 05/11/2026 (UTC). Última release publicada: v1.14.0.
Sessões revogáveis, dashboard mensal e CRUD web de transações publicados.
Backup contínuo permanece pendente.

## Entregue

- CRUD web de transações com filtros e paginação (#167), no repositório frontend:
  [v1.14.0](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/releases/tag/v1.14.0).
  Integrado às sessões revogáveis da v1.13.0.
  [Contratos e limites](frontend-transactions.md), [notas](releases/v1.14.0.md).

- Dashboard mensal com cards, gráficos, tabela acessível e resumo autenticado da API:
  [v1.12.0](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/releases/tag/v1.12.0),
  issue [#164](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/164).
  [Notas e evidências](releases/v1.12.0.md). Os demais fluxos da #122 continuam abertos.

- Lembretes assíncronos via RabbitMQ: [v1.8.0](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/releases/tag/v1.8.0).
- Observabilidade inicial: [v1.8.1](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/releases/tag/v1.8.1); deploy e acesso privado: [v1.9.1](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/releases/tag/v1.9.1).
- Criptografia inicial e suporte a PDF, imagem e áudio: [v1.8.2](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/releases/tag/v1.8.2), issues [#81](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/81) e [#82](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/82). OCR e transcrição são opcionais e dependem de configuração.
- Cobertura geral de testes: [v1.8.3](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/releases/tag/v1.8.3), issue [#42](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/42).
- Proteção de Redis, RabbitMQ, logs e procedimentos de backup: [v1.8.4](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/releases/tag/v1.8.4), issue [#188](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/188).
- Rotação segura de chaves, com execução opt-in: [v1.9.0](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/releases/tag/v1.9.0), issue [#187](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/187).
- Alertas financeiros, resumos automáticos e preferências Telegram: [v1.10.0](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/releases/tag/v1.10.0), issue [#119](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/119) e subtarefas #140–#145.

- Governança de releases e documentação reconciliada: [v1.10.1](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/releases/tag/v1.10.1), issue [#123](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/123).

- Idempotência REST/Telegram, consistência de centavos, limites de autenticação,
  isolamento, resumos opt-in e builds Java sem root: [v1.11.0](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/releases/tag/v1.11.0).
  Issues #132, #134, #182, #215 e #217; promoção no PR #224.
  [Notas e evidências da publicação](releases/v1.11.0.md).

- Sessão web com cookie protegido no frontend, contrato de origem assinada da API,
  runbook/playbook e ferramentas opt-in de backup: [v1.11.1](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/releases/tag/v1.11.1).
  [Notas e evidências da publicação](releases/v1.11.1.md). Backup contínuo não ativado.

## Release preparada

- **v1.13.0 — sessões revogáveis:** logout no servidor, access de 15 minutos,
  refresh rotativo, ociosidade de 1 hora com aviso de 60 segundos e coordenação
  entre abas no frontend. Migration V18 e novo login obrigatórios na publicação.
  [Escopo e validação](releases/v1.13.0.md). Confirmar promoção pelo SHA e health
  checks; a implementação preparada não comprova publicação em produção.

## Próximos temas

- [Melhorias da landing page (#208)](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/208): identidade visual, animações, responsividade e acessibilidade, no repositório do frontend.

- [Planos, assinatura e limites (#121)](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/121): definir o contrato do produto antes de cobrança; preservar a instalação self-hosted.
- [Dashboard web inicial (#122)](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/122): neste repositório, limitar o trabalho aos contratos e endpoints da API; o frontend não está aqui. O resumo mensal da [#164](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/164) foi publicado; o CRUD de transações (#167) foi publicado na v1.14.0; os demais fluxos continuam nesta frente.
- [IA como camada de enriquecimento com fallback determinístico (#120)](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/120): evolução além da interpretação OpenAI já disponível.

## Frentes abertas de manutenção

- [Isolamento operacional (#219)](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/219),
  [backup e restauração (#220)](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/220) e
  [manutenção e privilégios (#221)](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/221):
  acompanhamento da instalação self-hosted; dados operacionais e achados sensíveis ficam privados.
  Política dos artefatos Java em [Builds e imagens](security/container-builds.md).
  Procedimentos em [Runbook](operations/runbook.md) e [Playbook](operations/incident-playbook.md);
  guias manuais não encerram a automação/verificação contínua dessas frentes.
  A [automação opt-in de backup](operations/automated-backup.md) prepara a #220;
  destino externo, ativação, alertas e recuperação completa da aplicação permanecem pendentes.
- [Evolução gradual da arquitetura (#37)](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/37).
- [Governança e contribuição open source (#117)](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/117): guias públicos já existem; conferir os critérios e subtarefas restantes antes de fechar.
- [Proteção de campos textuais pesquisáveis (#186)](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues/186): extensão da proteção inicial, com análise de impacto nas buscas.

Há subtarefas abertas que podem sobrepor entregas já publicadas. Antes de iniciar uma, conferir o código e os critérios para evitar duplicar trabalho; não tratá-las como concluídas apenas pelo título.

Atualizar este documento no PR que muda o estado de uma frente e reconciliá-lo antes de cada promoção, conforme [Governança de releases](releases.md). Consulte as [issues abertas](https://github.com/BryanPinheiro77/FinanceBot-BackEnd/issues) para o estado detalhado e o [changelog](../CHANGELOG.md) para o histórico.

## Segurança do vínculo Telegram — em desenvolvimento

- #241 e #242: correções locais de identidade pessoal, confirmação autenticada pelo
  bot, cota de tentativas e consumo único do código; publicação pendente.
- #243, #244 e #245: revalidação versionada de lembretes, proteção do processamento
  de mídia e limite de parcelas implementados na branch de correções; validação e
  publicação acompanhadas no [registro de segurança](security/security-issues-follow-up.md).
- #247: inspeção passiva da instalação realizada; validar demais instalações e
  comportamento operacional em ambiente isolado.
- #246: imagens e armazenamento histórico inspecionados; tratamento das pendências
  operacionais acompanhado em registro privado, antes da próxima release.
  Sem confirmação de exposição de credenciais.
