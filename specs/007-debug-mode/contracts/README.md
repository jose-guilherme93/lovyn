# Contracts: Debug Mode

## Interface: DebugModeProvider

Ponto único de acesso para verificar e alternar o Modo Debug.

```kotlin
object DebugModeProvider {
    fun isDebugMode(context: Context): Boolean
    fun setDebugMode(context: Context, enabled: Boolean)
    fun getDebugSettings(context: Context): DebugSettings
}
```

## Interface: MockDataProvider

Responsável por popular e limpar dados mockados no Room.

```kotlin
class MockDataProvider(context: Context) {
    suspend fun populateMockData()
    suspend fun clearMockData()
    fun isDebugPartner(uuid: String): Boolean
}
```

## Interface: DebugSignalingManager

Substituto do `CallSignalingManager` que simula respostas sem HTTP.

```kotlin
class DebugSignalingManager : CallSignalingManager {
    override suspend fun sendOffer(offer: CallOffer): Boolean  // retorna true
    override suspend fun sendAnswer(answer: CallAnswer): Boolean  // retorna true
    override suspend fun sendIceCandidate(candidate: IceCandidateMessage): Boolean  // retorna true
    override suspend fun sendHangup(hangup: CallHangup): Boolean  // retorna true
}
```

## Interface: DebugBanner

Componente Compose para exibir o indicador visual.

```kotlin
@Composable
fun DebugBanner(modifier: Modifier = Modifier)
```

## Modified Contracts

### SettingsScreen (modificado)

Adicionar switch "Modo Debug" na seção de desenvolvimento:

```kotlin
// SettingsScreen.kt — novo item na lista de configurações
SwitchPreference(
    title = "Modo Debug",
    summary = "Simular parceiro para testes",
    checked = debugModeEnabled,
    onCheckedChange = { viewModel.toggleDebugMode(it) }
)
```

### ChatTopBar / HomeScreen (modificado)

Condicionalmente mostrar banner e badge:

```kotlin
// Envolver conteúdo existente com:
if (isDebugMode) {
    DebugBanner()
}
```

### RepositoryProvider (modificado)

Prover `MockDataProvider` quando em modo debug:

```kotlin
fun getCallSignalingManager(context: Context): CallSignalingManager {
    return if (DebugModeProvider.isDebugMode(context)) {
        DebugSignalingManager()
    } else {
        CallSignalingManager(context)
    }
}
```
