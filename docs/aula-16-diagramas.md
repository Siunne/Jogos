# Diagramas — Aula 16

## Modelo e estados

```mermaid
erDiagram
    PESSOA ||--o| CONTA_ACESSO : vincula
    CONTA_ACESSO ||--o{ SESSAO_REFRESH_TOKEN : possui
    SESSAO_REFRESH_TOKEN {
        bigint id PK
        bigint conta_acesso_id FK
        uuid familia_id
        varchar token_hash UK
        timestamptz criada_em
        timestamptz ultima_atividade_em
        timestamptz expira_em
        timestamptz utilizada_em
        timestamptz revogada_em
        varchar motivo_revogacao
    }
```

```mermaid
stateDiagram-v2
    [*] --> Disponivel : login ou rotação
    Disponivel --> Utilizada : refresh aceito e sucessor inserido
    Disponivel --> Expirada : tempo atinge limite
    Expirada --> Revogada : refresh registra motivo
    Disponivel --> Revogada : logout ou conta inativa observada
    Utilizada --> Revogada : replay ou outro encerramento da família
    note right of Revogada
      O uso anterior permanece registrado.
      A primeira revogação é preservada.
    end note
```

## Limites e atividade orientada

```mermaid
timeline
    title Família iniciada às 08:00 UTC
    08h00 : Login emite R1 e JWT válido até 08h30
    08h20 : R1 usado e R2 atual
    08h40 : R2 usado e R3 atual
    08h41 : Replay de R1 revoga R1 R2 e R3
    09h10 : R3 atingiria inatividade sem replay ou nova atividade
    16h00 : Absoluto original em qualquer geração
```

## Login e renovação

```mermaid
sequenceDiagram
    participant C as Cliente
    participant S as Serviço
    participant D as PostgreSQL
    participant J as TokenService
    C->>S: Login ou refresh
    S->>D: Projetar ID por login ou hash
    S->>D: Conta FOR UPDATE e Pessoa FOR SHARE
    alt Login
        S->>S: AuthenticationManager valida BCrypt e disponibilidade
        S->>S: Criar família e limite absoluto
    else Rotação aceita
        S->>D: Buscar geração com PESSIMISTIC_WRITE
        S->>S: Medir tempo e revalidar disponibilidade e perfis
        S->>D: Marcar geração anterior usada
    end
    S->>D: Salvar somente hash do novo refresh
    S->>J: Assinar JWT com novo jti e sid da família
    S->>D: Commit
    S-->>C: 200 com novo par e no-store
```

## Replay e commit antes do erro HTTP

```mermaid
sequenceDiagram
    participant C as Cliente
    participant A as Controller
    participant S as Proxy transacional e serviço
    participant D as PostgreSQL
    C->>A: Refresh com R1 já usado
    A->>S: renovar
    S->>D: Bloquear conta depois Pessoa e R1
    S->>D: Revogar todas as gerações pendentes da família
    S->>S: Lançar RefreshTokenInvalidoException
    S->>D: Commit pela regra noRollbackFor
    S-->>A: Propagar rejeição ao tratamento global
    A-->>C: 401 genérico
```

## Logout local e global

```mermaid
sequenceDiagram
    participant C as Cliente
    participant S as Serviço de sessão
    participant D as PostgreSQL
    alt Logout local
        C->>S: Corpo com refresh
        S->>D: ID por hash e lock da conta e da geração
        S->>D: Revogar família se credencial corresponder
    else Logout global
        C->>S: Bearer verificado pelo Resource Server
        S->>D: Resolver conta da família assinada ou sub legado
        S->>D: Lock da conta e revogação de todas as suas famílias
    end
    S->>D: Commit
    S-->>C: 204
```

## Ordem de locks

```mermaid
flowchart LR
    Login[Login e refresh] --> Conta[Conta FOR UPDATE]
    Perfil[Alteração de perfis] --> Adv[Advisory lock administrativo]
    Adv --> Conta
    Adv --> AtualizaPessoa[UPDATE Pessoa]
    Adv --> AtualizaConta[UPDATE Conta para status ou senha]
    Conta --> Pessoa[Pessoa FOR SHARE, login ou refresh]
    Pessoa --> Geracao[Geração PESSIMISTIC_WRITE, refresh]
    Conta --> Local[Geração PESSIMISTIC_WRITE, logout local]
    Conta --> Global[Revogações da conta, logout global]
    Conta --> Perfis[Coleção de perfis, alteração administrativa]
```
