# Aula 16 — Ciclo de vida dos tokens no Jogos

O Jogos mantém o OAuth2 Resource Server para verificar localmente a assinatura e os claims do JWT de acesso. As operações de renovação e logout consultam o estado das sessões no PostgreSQL. O login existente continua usando o `AuthenticationManager`, BCrypt e as regras de `ContaAcesso` e `Pessoa`. [Material oficial da Aula 16](https://github.com/jeffersonarpasserini/suporteos2026/blob/main/docs/16aula/16aula.md)

## Credenciais e duração

| Limite | Padrão | Aplicação |
|---|---:|---|
| JWT de acesso | 30 min | `exp` é exclusivo. Continua fixo por emissão, mesmo perto do limite da família. |
| Inatividade | 30 min | Conta desde a criação da geração atual. Só login ou rotação inicia um intervalo. |
| Família | 8 h | Definido no login e herdado por todas as gerações. `refreshTokenExpiresAt` publica esse limite. |

No instante exato de qualquer limite, a credencial correspondente vence. Uma rotação no último microssegundo válido pode produzir um JWT utilizável após a expiração absoluta da família. Logout, replay, troca de senha, alterações de perfis e bloqueio não alteram os JWTs já emitidos. A troca de senha só afeta a autenticação com senha a partir da confirmação da alteração. Um bloqueio ou a inativação da Pessoa impede a próxima renovação enquanto a conta não puder autenticar. Quando o refresh observa esse estado, encerra a família com `CONTA_INATIVA`.

`SecureRandom` fornece 32 bytes por credencial. Base64 URL-safe sem padding produz 43 caracteres. SHA-256 sobre a sequência original em UTF-8 gera o hash hexadecimal de 64 caracteres usado na consulta. A alta entropia permite esse hash determinístico. Senhas humanas possuem previsibilidade maior e seguem com BCrypt, cujo custo dificulta tentativas após um vazamento. As duas credenciais só aparecem nos corpos HTTP previstos e no estado local do consumidor. Use TLS, evite logs de corpos e cabeçalhos e descarte o par ao encerrar sua sessão.

## Modelo, esquema e configuração

Cada linha de `sessao_refresh_token` é uma geração. `familia_id` é um UUID PostgreSQL e `sid` leva sua representação textual no JWT. `criada_em` e `ultima_atividade_em` iniciam juntas em cada geração. `utilizada_em` e `revogada_em` são marcas persistidas e podem coexistir. Expiração por tempo é derivada até uma tentativa de renovação registrar a revogação. As gerações utilizadas são mantidas para reconhecer replay. O primeiro motivo e o instante de revogação permanecem nas solicitações repetidas.

O Liquibase acrescenta dois changeSets em `007-sessoes-refresh-token.yaml`, chegando a 51 a partir dos 49 do Jogos. O exemplo Suporte OS chega a 36 por ter outro histórico. A tabela contém chave estrangeira com `ON DELETE CASCADE` para a exclusão física de conta e índices por conta e família, além da unicidade de `token_hash`. O Jogos não expõe exclusão física de conta por HTTP. O Hibernate valida o esquema com `ddl-auto=validate`.

| Variável | Propriedade | Padrão |
|---|---|---|
| `REFRESH_TOKEN_IDLE_TIMEOUT` | `app.security.refresh-token.idle-timeout` | `PT30M` |
| `REFRESH_TOKEN_ABSOLUTE_EXPIRATION` | `app.security.refresh-token.absolute-expiration` | `PT8H` |

Durações devem ser positivas, expressáveis em microssegundos, com absoluto maior que inatividade. O serviço reutiliza o `Clock` UTC da infraestrutura JWT. Instantes da sessão são truncados para microssegundos para corresponder à precisão do PostgreSQL. Instantes de uma geração não retrocedem antes da última transição persistida. Em múltiplas instâncias, mantenha os relógios sincronizados para preservar a política de tempo.

## API

| POST em `/api/autenticacao` | Entrada | Resultado |
|---|---|---|
| `/login` | Login e senha, público | `200` com par, `400` para JSON ou campos inválidos, `401` para autenticação recusada |
| `/refresh` | `refreshToken` no corpo, público | `200` com novo par, `400` para JSON inválido, `401` para credencial ausente, inválida ou sessão indisponível |
| `/logout` | `refreshToken` no corpo, público | `204` inclusive com credencial ausente, malformada, desconhecida ou já revogada, `400` para JSON inválido |
| `/logout-todos` | Bearer de OPERADOR ou ADMINISTRADOR, sem corpo | `204` para as famílias da própria conta, `401` para Bearer ausente ou inválido |

Nos dois retornos com credenciais, `Cache-Control: no-store` acompanha `accessToken`, `tokenType`, `expiresIn`, `expiresAt`, `refreshToken` e `refreshTokenExpiresAt`. O refresh usa a mensagem genérica **Refresh token inválido ou expirado**. O Resource Server roda antes da autorização de rota. Um Bearer explicitamente enviado e rejeitado resulta em `401` do filtro, inclusive em rotas públicas. Envie refresh no corpo, sem Bearer.

O OpenAPI de login e refresh documenta o `401` com `anyOf`: `ApiError` descreve a rejeição MVC com seis campos, e `ErroAutenticacao` descreve a rejeição Bearer, com `status`, `message` e o cabeçalho `WWW-Authenticate`. O corpo completo também pode satisfazer o schema curto, portanto a composição admite mais de uma alternativa. Os testes exercitam os quatro corpos HTTP e validam exemplos nos schemas publicados.

Um token legado válido sem `sid` mantém a mesma política de autorização e a validade original. Quando presente, `sid` deve ser um UUID canônico assinado. O logout global usa a família assinada e seu vínculo com o login. Para JWTs legados, resolve o login autenticado e bloqueia a linha da conta encontrada. A identidade do login é estável no modelo HTTP atual. Se uma intervenção direta de DBA apagar uma conta e recriar seu login durante a validade de um JWT legado, a aplicação não tem um identificador histórico naquele JWT para distinguir as duas contas. Uma família removida via cascade deixa de identificar a conta para JWTs com `sid`.

## Concorrência e diagnóstico

A [decisão arquitetural](aula-16-arquitetura.md) descreve o cliente e a política de sessão. O [guia de concorrência](aula-16-concorrencia.md) detalha os locks e a fronteira transacional. Os [diagramas](aula-16-diagramas.md) mostram os fluxos. As [evidências](aula-16-evidencias.md) registram as atividades e a [matriz](aula-16-conformidade.md) relaciona os resultados ao material.

| Sintoma | Inspeção |
|---|---|
| Primeiro refresh retorna `401` | Conferir corpo, limites e estado da conta e Pessoa. Consultar o motivo no banco sem selecionar o hash. |
| Sucessor passa a retornar `401` após retry de geração antiga | Conferir `utilizada_em` e o motivo `REUTILIZACAO`, depois iniciar novo login. |
| JWT continua aceito após logout | Conferir `exp`. Logout encerra renovação. |
| Variação de perfis entre JWTs | Comparar `iat` e os perfis no momento de cada emissão. |
| Aplicação falha na inicialização | Conferir as duas durações, o perfil ativo e a aplicação da migração 007. |
| Suspeita de disputa pelo lock | Inspecionar `pg_blocking_pids(pid)` em `pg_stat_activity` sem coletar parâmetros ou credenciais. |

### Discussão da seção 29

1. **Por que não usar JWT de oito horas?** O JWT roubado teria uma janela de oito horas sem as verificações de disponibilidade, perfis atuais, replay e logout aplicadas à renovação.
2. **Por que guardar gerações utilizadas?** O hash antigo permite reconhecer a família e encerrar o sucessor quando a credencial usada reaparece.
3. **O que muda com duas instâncias?** O PostgreSQL compartilha o lock da conta entre processos. A segunda transação espera e lê o estado confirmado. Um lock Java teria alcance de um processo.
4. **Qual o custo de consultar sessão a cada chamada?** Cada recurso protegido dependeria de latência e disponibilidade de armazenamento. Se houver cache, seria preciso definir tolerância a dados obsoletos e propagação de revogações.
5. **Quando um cookie é preferível ao armazenamento JavaScript?** Um navegador se beneficia de `HttpOnly` para reduzir a extração direta do segredo por scripts. `Secure`, `SameSite`, HTTPS e defesas CSRF atendem ao envio automático. XSS ainda pode acionar operações com a sessão existente.
6. **Quanto tempo guardar revogações?** Para reconhecer replay, retenha gerações enquanto a família puder ser renovada. Depois do absoluto, estabeleça prazo conforme investigação, privacidade, custo e política de retenção. A Aula 16 mantém o histórico e não agenda exclusões.

[Seção 29 do material oficial](https://github.com/jeffersonarpasserini/suporteos2026/blob/main/docs/16aula/16aula.md#29-orienta%C3%A7%C3%B5es-ao-professor)

## Referências complementares

- Rotação de refresh tokens e detecção de replay. [RFC 9700, §4.14](https://www.rfc-editor.org/rfc/rfc9700.html#section-4.14)
- Armazenamento de credenciais e mitigação de exposição em clientes web. [OWASP Session Management Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html)
- Verificação de JWT no Resource Server. [Spring Security](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html)
