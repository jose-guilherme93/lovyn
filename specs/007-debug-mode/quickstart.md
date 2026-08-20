# Quickstart: Debug Mode

**Objetivo**: Validar que o Modo Debug funciona e permite testar o app sem parceiro real.

## Pré-requisitos

- Android Studio Hedgehog (2023.1.1+) ou superior
- Dispositivo/emulador Android (API 26+)
- Build variant `debug`

## Setup

```bash
# Certifique-se de estar no branch correto
git checkout 007-debug-mode

# Compilar e instalar
./gradlew installDebug
```

## Cenários de Validação

### Cenário 1: Ativar Modo Debug

1. Abra o app → vá em **Configurações** (ícone de engrenagem)
2. Role até a seção **Desenvolvimento**
3. Toque no switch **"Modo Debug"** para ativar
4. ✅ **Esperado**: Toast "Modo Debug ativado" aparece
5. ✅ **Esperado**: Banner "MODO DEBUG" amarelo/preto aparece no topo de todas as telas
6. ✅ **Esperado**: HomeScreen mostra "Debug Partner" como online

### Cenário 2: Navegar com parceiro simulado

1. Com Modo Debug ativo, toque no card do parceiro no HomeScreen
2. ✅ **Esperado**: ChatScreen abre com nome "Debug Partner"
3. ✅ **Esperado**: É possível digitar e enviar mensagens (salvas localmente)
4. ✅ **Esperado**: Botão de chamada de voz está visível no ChatTopBar

### Cenário 3: Chamada de voz simulada

1. Com Modo Debug ativo, toque no botão de chamada no ChatScreen
2. ✅ **Esperado**: CallActivity abre e mostra transição CONNECTING → CONNECTED
3. ✅ **Esperado**: Timer da chamada começa a contar
4. ✅ **Esperado**: Mute, speaker e encerrar funcionam sem crash
5. ✅ **Esperado**: Ao encerrar, o registro aparece no histórico

### Cenário 4: PartnerProfileScreen com dados mockados

1. Com Modo Debug ativo, vá para PartnerProfileScreen
2. ✅ **Esperado**: "Histórico de Chamadas" mostra entradas simuladas
3. ✅ **Esperado**: Fotos e posts mockados aparecem (se suportado)

### Cenário 5: Desativar Modo Debug

1. Vá em Configurações → desative o switch "Modo Debug"
2. ✅ **Esperado**: Banner "MODO DEBUG" desaparece
3. ✅ **Esperado**: Parceiro simulado não aparece mais no HomeScreen
4. ✅ **Esperado**: Não há dados residuais do debug no banco

### Cenário 6: Bloqueio se já pareado

1. Faça o pareamento real com um dispositivo (Tailscale)
2. Tente ativar o Modo Debug
3. ✅ **Esperado**: Toast "Desative o pareamento atual antes de usar o Modo Debug" aparece
4. ✅ **Esperado**: Modo Debug não é ativado

## Testes Unitários

```bash
# Executar testes do Modo Debug
./gradlew testDebugUnitTest --tests "*DebugModeProvider*"
./gradlew testDebugUnitTest --tests "*MockDataProvider*"
./gradlew testDebugUnitTest --tests "*DebugSignalingManager*"
```

## Testes de UI (Compose)

```bash
# Executar testes de UI (se implementados)
./gradlew connectedDebugAndroidTest --tests "*DebugBannerTest*"
```

## Rollback

Para desativar completamente (sem abrir o app):

```bash
adb shell am broadcast -a debug_mode_disable
# OU
adb shell pm clear com.example.lovyn
```
