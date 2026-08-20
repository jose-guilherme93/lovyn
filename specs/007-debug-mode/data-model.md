# Data Model: Debug Mode

## Entities

### DebugSettings (SharedPreferences)

| Field | Type | Default | Description |
|-------|------|---------|-------------|
| `isDebugMode` | Boolean | `false` | Se o modo debug está ativo |
| `debugActivatedAt` | Long | `0` | Timestamp da ativação |

Armazenado em SharedPreferences separadas (não em Room) para não contaminar o banco real.

### Mocked Data (Room)

Os seguintes dados são inseridos no Room database quando o Modo Debug é ativado, usando o UUID `debug-partner-uuid` como identificador do parceiro:

#### messages

| Field | Value |
|-------|-------|
| `senderId` | Alterna entre "debug-partner-uuid" e o nome do usuário local |
| `receiverId` | O oposto de senderId |
| `text` | Mensagens predefinidas ("Olá! Isso é uma mensagem de teste.", "Testando o modo debug :)", etc.) |
| `type` | `"TEXT"` |
| `timestamp` | Timestamps espaçados em intervalos regulares |
| `isRead` | `true` |

#### call_log

| Field | Value |
|-------|-------|
| `partnerUuid` | `"debug-partner-uuid"` |
| `direction` | `INCOMING` e `OUTGOING` alternados |
| `state` | `ENDED` |
| `durationSeconds` | Valores entre 30 e 300 |
| `startedAt` | Timestamps nos últimos 7 dias |

#### feed_posts

| Field | Value |
|-------|-------|
| `authorId` | `"debug-partner-uuid"` |
| `content` | Posts predefinidos ("Testando o app!", "Modo debug ativado 🎉") |
| `imagePath` | `null` |
| `createdAt` | Timestamps recentes |

#### chat_settings (para o parceiro)

| Field | Value |
|-------|-------|
| `partnerUuid` | `"debug-partner-uuid"` |
| `partnerName` | `"Debug Partner"` |
| `partnerPhotoPath` | `null` (ou recurso drawable de placeholder) |
| `partnerAddress` | `"127.0.0.1"` |
| `pairingToken` | `"debug-token"` |
| `isPaired` | `true` |

## State Transitions

```
[Modo Debug OFF] --(ativar switch)--> [Modo Debug ON]
                                         |
                                         v
                              Injetar dados mockados no Room
                              Atualizar SettingsEntity com parceiro fake
                              Exibir banner "MODO DEBUG"
                                         |
                                         v
[Modo Debug ON] --(desativar switch)--> [Modo Debug OFF]
                                         |
                                         v
                              Remover dados mockados do Room
                              Restaurar SettingsEntity original
                              Esconder banner "MODO DEBUG"
```

## Validation Rules

- Ativação é bloqueada se `isPaired == true` e não é o parceiro debug (toast de aviso)
- Dados mockados usam `isDebug = true` implícito (identificado pelo UUID `debug-partner-uuid`)
- Ao desativar, deleta-se `WHERE partnerUuid = 'debug-partner-uuid'` das tabelas relevantes
