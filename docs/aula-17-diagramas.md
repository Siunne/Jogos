# Diagramas — Aula 17

## Modelo persistente

```mermaid
erDiagram
    PROTECAO_AUTENTICACAO {
      bigint id PK
      varchar chave_login UK
      int falhas_consecutivas
      timestamptz janela_iniciada_em
      timestamptz bloqueada_ate
    }
    EVENTO_SEGURANCA {
      bigint id PK
      varchar tipo
      timestamptz ocorrido_em
      bigint ator_conta_id
      bigint alvo_conta_id
      varchar identificador_hash
      varchar endereco_origem
    }
```

Os IDs históricos e a chave de correlação são valores, sem relacionamentos JPA.

## Login protegido

```mermaid
sequenceDiagram
    participant Cliente
    participant Login
    participant Banco
    participant Auth as AuthenticationManager
    Cliente->>Login: Credenciais sintéticas
    Login->>Banco: Upsert e lock do contador
    alt Prazo ativo
        Login->>Banco: Registrar recusa
        Login-->>Cliente: 401 genérico após commit
    else Tentativa permitida
        Login->>Banco: Estabilizar conta e Pessoa
        Login->>Auth: Autenticar
        alt Sucesso
            Login->>Banco: Criar sessão, limpar contador e gravar evento
            Login-->>Cliente: 200 após commit
        else Falha de credenciais
            Login->>Banco: Atualizar falhas e eventos
            Login-->>Cliente: 401 genérico após commit
        end
    end
```

## Estados do contador

```mermaid
stateDiagram-v2
    [*] --> SemFalhas
    SemFalhas --> Observacao: primeira falha abaixo do limite
    SemFalhas --> Bloqueada: limite configurado igual a um
    Observacao --> Observacao: nova falha ou janela reiniciada
    Observacao --> Bloqueada: atinge o limite
    Bloqueada --> Bloqueada: recusa ativa ou novo bloqueio com limite um
    Bloqueada --> Observacao: falha no prazo ou depois, limite maior que um
    Bloqueada --> SemFalhas: sucesso no prazo ou depois
    Observacao --> SemFalhas: sucesso
```

## Linha do tempo de exemplo

```mermaid
timeline
    title Janela e bloqueio padrão
    12h00 : Primeira falha
    12h02 : Segunda falha
    12h04 : Terceira falha
    12h06 : Quarta falha
    12h08 : Quinta falha e ativação
    12h10 : Senha correta recusada
    12h23 : Nova tentativa permitida
```

## Persistência após 401

```mermaid
flowchart LR
    A[Credencial rejeitada] --> B[Atualizar contador]
    B --> C[Gravar evento de falha e ativação quando cabível]
    C --> D[Confirmar transação]
    D --> E[Responder 401 MVC]
    C --> F[Se gravação falhar, rollback e 503]
```

## Concorrência com upsert

```mermaid
sequenceDiagram
    participant A as Transação A
    participant PG as PostgreSQL
    participant B as Transação B
    A->>PG: Upsert e lock do hash
    B->>PG: Mesmo hash, espera
    A->>PG: De 3 para 4 e commit
    PG-->>B: Lock liberado
    B->>PG: De 4 para 5, ativação única e commit
```

## Alteração administrativa

```mermaid
sequenceDiagram
    participant Admin
    participant Contas
    participant PG as PostgreSQL
    Admin->>Contas: Alterar status com Bearer
    Contas->>PG: Advisory lock e lock da conta alvo
    Contas->>Contas: Validar regras administrativas
    Contas->>PG: Aplicar mudança e registrar ator e alvo
    alt Evento gravado
        Contas-->>Admin: 200 após commit
    else Auditoria indisponível
        Contas-->>Admin: 503 após rollback
    end
```

## Consulta administrativa

```mermaid
flowchart LR
    HTTP[GET auditoria] --> Filtro[SecurityConfig exige ADMINISTRADOR]
    Filtro --> Servico[PreAuthorize exige ADMINISTRADOR]
    Servico --> Banco[Filtro e ordem por instante e ID]
    Banco --> DTO[PaginaResponse com DTO seguro]
```

## Refresh e logout

```mermaid
flowchart TD
    A[Refresh ou logout] --> B[Identificar conta e obter locks da Aula 16]
    B --> C{Resultado}
    C -->|refresh aceito| D[Rotação e REFRESH_SUCESSO]
    C -->|refresh recusado| E[Revogação se aplicável e REFRESH_FALHA]
    C -->|logout com efeito| F[Revogação e evento de logout]
    C -->|logout sem efeito| G[204 idempotente]
    D --> H[Commit e 200]
    E --> I[Commit e 401]
    F --> J[Commit e 204]
```
