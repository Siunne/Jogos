# Decisão arquitetural — credenciais e sessões do Jogos

## Cliente e política temporal

1. **Access token.** No Postman/Newman o par fica em variáveis locais da execução e o JWT vai no Bearer de rotas protegidas. Em um cliente web futuro, manter o access token em memória limita a persistência após fechar a página. XSS ainda pode acessar memória e invocar a API.
2. **Refresh token.** No laboratório, a credencial fica no par local e vai no corpo de refresh e logout. Um futuro cliente web pode usar cookie `HttpOnly`, `Secure` e `SameSite`, com política de CSRF e validação de origem adequadas ao envio automático. O Jogos implementa o transporte por JSON. Fora do laboratório, use HTTPS e controle a exposição de corpos e cabeçalhos em clientes, proxies e logs.
3. **Durações.** JWT de 30 minutos preserva a política da Aula 15. Inatividade de 30 minutos limita a retomada sem atividade. O absoluto de 8 horas limita uma sessão ativa aproximadamente a um turno. O cliente renova antes de atingir a inatividade, inclusive quando o JWT ainda é utilizável.
4. **JWT após logout.** Acesso previamente emitido permanece utilizável até o `exp` vigente, com os perfis originais. Uma denylist consultada por `sid` permitiria revogação imediata, com uma consulta adicional, dependência de disponibilidade e decisões de cache e retenção.
5. **Ameaça mitigada.** Cada refresh gera um sucessor. A reapresentação do anterior encerra a família, inclusive o sucessor de quem venceu a corrida. O primeiro uso de uma credencial roubada ainda pode prosperar. O cliente substitui o par em uma única operação e mantém um refresh em andamento por sessão, inclusive entre abas.
6. **Renovações simultâneas.** O lock da linha de conta no PostgreSQL serializa as transações entre instâncias. Para duas requisições idênticas, uma pode receber `200`. A outra constata o uso e revoga a família com `401`. O primeiro `200` pode carregar um sucessor que já foi revogado pela segunda transação.
Consulte a [estratégia de concorrência](aula-16-concorrencia.md) para a ordem de aquisição e os resultados condicionados à serialização.
