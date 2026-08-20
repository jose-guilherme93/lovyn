# Research: Debug Mode

**Phase**: 0 (Outline & Research) | **Date**: 2026-06-15

## Overview

Nenhum "NEEDS CLARIFICATION" foi identificado no Technical Context, pois o projeto já possui stack tecnológica definida e o Modo Debug é uma feature puramente local que não introduz novas dependencies externas.

## Decisions

### Decision 1: Armazenamento do toggle de debug

**Decision**: Usar SharedPreferences (via `PreferenceManager` ou `DataStore`)

**Rationale**: O toggle de debug é uma configuração simples (booleano) que não precisa de Room. SharedPreferences é a abordagem mais leve.

**Alternatives considered**:
- Room → Overkill para um único booleano
- DataStore → Possível, mas SharedPreferences é mais simples e já usado no projeto para configurações similares

### Decision 2: Geração de dados mockados

**Decision**: Injetar dados diretamente nos DAOs do Room via `MockDataProvider`

**Rationale**: O app já usa Room como fonte da verdade. Injetar dados mockados nos mesmos DAOs garante que a UI os exiba sem modificações adicionais. A limpeza é feita deletando registros com um marcador `isDebug = true` ou pelo UUID do parceiro debug.

**Alternatives considered**:
- ViewModel separado → Duplicaria lógica de UI
- Repositório falso → Injetável, mas exigiria refatoração maior do DI

### Decision 3: Simulação de chamada (WebRTC loopback)

**Decision**: `DebugSignalingManager` implementa a mesma interface (`sendOffer`, `sendAnswer`, etc.) mas responde com sucesso imediato sem HTTP. Para WebRTC, usar o modo loopback do próprio PeerConnectionFactory ou simplesmente não criar PeerConnection real e simular as transições de estado manualmente no `CallService`.

**Rationale**: WebRTC loopback real exigiria duas PeerConnections no mesmo dispositivo, o que é complexo e frágil. Simular as transições de estado é mais confiável para testar UI.

**Alternatives considered**:
- WebRTC loopback real com duas PeerConnections → Muito complexo, instável
- Mock completo do CallService → Perde teste de integração real

### Decision 4: Indicador visual "MODO DEBUG"

**Decision**: Banner fixo no topo da tela (Compose `Row` com fundo amarelo/preto) + badge no nome do parceiro

**Rationale**: Banner é o padrão Android para indicar modos de desenvolvimento (como "USB debugging enabled" do sistema). Um badge adicional no nome do parceiro evita confusão.

**Alternatives considered**:
- Toast/Snackbar → Desaparece rápido, fácil de ignorar
- Notification → Fora da tela, fácil de perder
- Apenas cor diferente → Muito sutil

## Resolved Unknowns

Todos os unknowns foram resolvidos acima. Nenhum NEEDS CLARIFICATION permanece.
