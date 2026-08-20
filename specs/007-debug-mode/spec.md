# Feature Specification: Debug Mode

**Feature Branch**: `007-debug-mode`

**Created**: 2026-06-15

**Status**: Draft

**Input**: User description: "preciso criar um modo de debug/teste no app. pq preciso simular que exista um parceiro pra conseguir fazer todos os testes antes de mandar pra produção. então vamos pensar na melhor formar de criar um modo de testes dentro do app, nas configurações"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Ativar modo debug e ver parceiro simulado (Priority: P1)

Um desenvolvedor precisa testar o comportamento completo do app sem depender de um segundo dispositivo físico com Tailscale pareado. Ele acessa as Configurações, ativa o "Modo Debug" e imediatamente passa a ter um parceiro simulado disponível — pode ver o perfil, trocar mensagens, iniciar chamadas, e testar todos os fluxos como se estivesse pareado com um dispositivo real.

**Why this priority**: Sem essa funcionalidade, todo o desenvolvimento e teste do app dependem de dois dispositivos físicos pareados via Tailscale, o que inviabiliza iterações rápidas.

**Independent Test**: Pode ser testado ativando o Modo Debug nas Configurações e verificando que o parceiro simulado aparece no HomeScreen, ChatScreen, PartnerProfileScreen e que chamadas podem ser iniciadas sem crash.

**Acceptance Scenarios**:

1. **Given** que o app está em estado limpo (sem pareamento), **When** o desenvolvedor ativa "Modo Debug" nas Configurações, **Then** o app passa a se comportar como se estivesse pareado: botão de chamada aparece, PartnerProfileScreen mostra dados simulados.
2. **Given** que o Modo Debug está ativo, **When** o desenvolvedor navega para o ChatScreen, **Then** vê um parceiro com nome "Debug Partner" e pode enviar mensagens que são armazenadas localmente.
3. **Given** que o Modo Debug está ativo, **When** o desenvolvedor desativa o Modo Debug, **Then** o app retorna ao estado normal (sem parceiro) e os dados de debug são limpos.

---

### User Story 2 - Simular chamada de voz completa (Priority: P2)

Um desenvolvedor precisa testar o fluxo completo de chamada de voz — recebimento, aceitação, mute, speaker, gravação, encerramento — sem precisar de um segundo dispositivo. O Modo Debug provê um servidor de sinalização local (loopback) e WebRTC em modo loopback para que todos os eventos de call sejam disparados.

**Why this priority**: Testar o fluxo de chamada é essencial antes de produção e atualmente requer dois dispositivos pareados.

**Independent Test**: Pode ser testado ativando o Modo Debug, iniciando uma chamada e verificando que todos os estados (CONNECTING, RINGING, CONNECTED, ENDED) são percorridos sem erro e a gravação é salva localmente.

**Acceptance Scenarios**:

1. **Given** que o Modo Debug está ativo, **When** o desenvolvedor toca no botão de chamada, **Then** a chamada progride pelos estados CONNECTING → CONNECTED e o timer começa a contar.
2. **Given** que a chamada simulada está ativa, **When** o desenvolvedor toca em mute, speaker ou encerrar, **Then** os respectivos eventos são processados sem crash.
3. **Given** que a chamada foi encerrada, **Then** um registro de chamada aparece no histórico e o arquivo de gravação (mesmo que vazio/simulado) é salvo.

---

### User Story 3 - Dados mockados para testes de UI (Priority: P3)

Um desenvolvedor precisa testar a interface do PartnerProfileScreen, FeedScreen e CalendarScreen com dados realistas sem precisar de um parceiro real ou servidor Bluesky. O Modo Debug popula o banco local com dados mockados para todas as seções.

**Why this priority**: Testes de UI sem dados reais deixam bugs escaparem para produção.

**Independent Test**: Pode ser testado ativando o Modo Debug e verificando que PartnerProfileScreen exibe fotos, posts e histórico de chamadas mockados.

**Acceptance Scenarios**:

1. **Given** que o Modo Debug está ativo, **When** o desenvolvedor abre o PartnerProfileScreen, **Then** vê fotos mockadas, posts mockados e histórico de chamadas simuladas.
2. **Given** que o Modo Debug está ativo, **When** o desenvolvedor abre o FeedScreen, **Then** vê posts mockados do parceiro.

---

### Edge Cases

- O que acontece se o usuário ativar Modo Debug enquanto já está pareado com um parceiro real? O modo real deve ter prioridade ou o debug deve ser ignorado com um aviso.
- O que acontece se o app for fechado e reaberto com Modo Debug ativo? Os dados mockados devem persistir enquanto o modo estiver ativo.
- Como limpar todos os dados mockados ao desativar o Modo Debug? Deve remover mensagens, chamadas, fotos e posts criados pelo modo debug.
- O modo debug deve ser claramente indicado na UI (um banner ou badge) para evitar que o desenvolvedor confunda dados mockados com dados reais.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: SettingsScreen MUST ter um switch "Modo Debug" na seção de desenvolvimento.
- **FR-002**: Sistema MUST gerar um SettingsEntity simulado (partnerAddress = "127.0.0.1", pairingToken = "debug-token", partnerUuid = "debug-partner-uuid", isPaired = true, partnerName = "Debug Partner") quando o Modo Debug for ativado.
- **FR-003**: Sistema MUST prover um CallSignalingManager simulado que responde a offer/answer/ICE/hangup com sucesso sem fazer requisições HTTP reais.
- **FR-004**: WebRTCManager MUST aceitar criar PeerConnection em modo loopback/local sem falhar quando em Modo Debug.
- **FR-005**: ChatScreen MUST mostrar o parceiro debug e permitir envio de mensagens que são salvas no banco local.
- **FR-006**: Sistema MUST popular dados mockados (mensagens, fotos, posts, histórico de chamadas) quando o Modo Debug for ativado pela primeira vez.
- **FR-007**: Sistema MUST exibir um banner "MODO DEBUG" persistente no topo da tela enquanto o modo estiver ativo.
- **FR-008**: Sistema MUST limpar todos os dados mockados (mensagens, chamadas, fotos, posts) ao desativar o Modo Debug.
- **FR-009**: Sistema MUST ignorar a ativação do Modo DEBUG se o usuário já estiver pareado com um parceiro real (exibir toast de aviso).
- **FR-010**: Modo Debug MUST ser indicado por um canal de notificação ou badge persistente para evitar confusão com dados reais.

### Key Entities

- **DebugSettings**: Configuração de debug armazenada em SharedPreferences (isDebugMode, createdAt).
- **MockDataProvider**: Serviço que gera e injeta dados mockados no Room database.
- **DebugSignalingManager**: Implementação alternativa de CallSignalingManager que simula respostas sem rede.
- **DebugBanner**: Componente de UI que exibe o indicador de modo debug.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Desenvolvedor consegue ativar o Modo Debug e ver parceiro simulado em menos de 3 segundos.
- **SC-002**: Todas as telas que dependem de parceiro (HomeScreen, ChatScreen, PartnerProfileScreen, SettingsScreen) funcionam sem crash com Modo Debug ativo.
- **SC-003**: Chamada de voz simulada completa o ciclo CONNECTING → CONNECTED → ENDED sem crash em 100% das tentativas.
- **SC-004**: Ao desativar o Modo Debug, 100% dos dados mockados são removidos e o app retorna ao estado limpo.
- **SC-005**: Banner "MODO DEBUG" é visível em todas as telas enquanto o modo estiver ativo.

## Assumptions

- O desenvolvedor tem o app instalado em modo debug (build variant "debug").
- Dados mockados são para teste visual apenas — não precisam ser semanticamente válidos ou realistas.
- O Modo Debug não substitui testes de integração reais com Tailscale, apenas acelera o desenvolvimento de UI e fluxos.
- WebRTC em loopback pode não reproduzir todas as condições de rede real (latência, perda de pacotes), mas é suficiente para testar a máquina de estados.
- O modo debug é independente do sistema de pareamento real — não altera configurações reais de Tailscale.<｜end▁of▁thinking｜>## Extension Hooks

**Automatic Pre-Hook**: git
Executing: `/speckit.git.feature`
EXECUTE_COMMAND: speckit.git.feature

<｜｜DSML｜｜tool_calls>
<｜｜DSML｜｜invoke name="bash">
<｜｜DSML｜｜parameter name="command" string="true">cd /home/joseti/StudioProjects/lovyn && git checkout -b 007-debug-mode 2>&1