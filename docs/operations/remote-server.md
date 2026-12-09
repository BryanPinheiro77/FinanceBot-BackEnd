# Servidor remoto

## Acesso

Os detalhes de acesso ficam somente no gerenciador de senhas e na configuração local do administrador. Não registrar neste repositório o hostname/IP Tailscale, usuário SSH, caminho do checkout ou comandos com dados reais do servidor.

No Mac, use um alias local no `~/.ssh/config`, com valores mantidos fora do projeto. Exemplo genérico:

```sshconfig
Host financebot-server
  HostName <tailscale-hostname-ou-ip-privado>
  User <usuario-do-servidor>
  IdentityFile ~/.ssh/<chave-privada>
```

Para rotina e resposta a falhas, use o [runbook](runbook.md) e o
[playbook de incidentes](incident-playbook.md). Este inventário é genérico e não
comprova a implementação de todos os controles em uma instalação.

## Diagnóstico inicial

```bash
tailscale status
ssh financebot-server
docker ps
docker compose version
```

Se o SSH falhar, confira o Tailscale no Mac e no notebook e depois o serviço SSH no notebook. Não exponha a porta SSH publicamente quando a rede Tailscale for suficiente.

## Checklist do notebook

- [ ] Tailscale inicia automaticamente e aparece conectado.
- [ ] O usuário do runner tem acesso ao Docker sem `sudo` interativo.
- [ ] O runner GitHub Actions está online.
- [ ] O diretório privado do checkout aponta para o repositório correto.
- [ ] Os dois `.env` existem e têm permissões restritas.
- [ ] `TELEGRAM_INTERNAL_TOKEN` existe nos dois `.env` e tem o mesmo valor, sem aparecer em logs.
- [ ] `backend-network` existe.
- [ ] Há backup criptografado e restauração verificável conforme [backup-restore.md](backup-restore.md).
- [ ] Redis exige autenticação e não publica porta fora da rede privada.
- [ ] RabbitMQ usa usuário e vhost dedicados; o usuário `guest` não é usado em produção.
- [ ] Logs e espaço em disco são monitorados.
- [ ] `OBSERVABILITY_BIND_ADDRESS` aponta para o IPv4 da Tailscale do servidor.
- [ ] `GRAFANA_ADMIN_PASSWORD` é forte, exclusiva e mantida somente no `.env` protegido.
- [ ] Grafana, Prometheus e Loki estão acessíveis somente pela interface Tailscale.

## Inspeção segura

### Espera pela rede na inicialização

Se `systemd-networkd-wait-online.service` falhar em um notebook conectado por
Wi-Fi, confira quais interfaces o serviço espera com
`systemctl cat systemd-networkd-wait-online.service`. Uma interface de cabo sem
conexão pode ser marcada com `optional: true` no bloco correspondente do Netplan.
Faça backup antes de editar e preserve a configuração do Wi-Fi.

Valide com `sudo netplan generate` e confira a configuração gerada do serviço.
Quando a mudança afetar somente as interfaces aguardadas, recarregue as unidades
com `sudo systemctl daemon-reload` e reinicie apenas
`systemd-networkd-wait-online.service`. Confirme que o serviço está ativo, consulte
`systemctl --failed --no-pager` e teste uma nova conexão SSH. A indicação
`Required For Online` de `networkctl` isoladamente não comprova quais interfaces
o serviço gerado pelo Netplan está aguardando.

Use `docker compose -f compose.prod.yml ps` para ver o estado dos serviços e `docker logs --tail=100 <container>` para consultar logs recentes.

Nunca cole `.env`, tokens, IPs privados, nomes de host ou logs com dados sensíveis em issues, PRs ou documentação pública.
