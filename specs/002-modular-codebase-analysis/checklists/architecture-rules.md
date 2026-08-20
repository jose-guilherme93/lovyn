# Architecture Rules Summary (L001-L030)

Based on `contracts/layer-rules.md`.

## Layer Definitions
- **UI Layer**: `com.example.lovyn.ui..`
- **ViewModel Layer**: `com.example.lovyn.ui.viewmodel..`, `com.example.lovyn.ui.screens..` (inner ViewModels)
- **Repository Layer**: `com.example.lovyn.data.repository..`
- **Data Layer (Local)**: `com.example.lovyn.data.local..`
- **Utility Layer**: `com.example.lovyn.util..`
- **Worker Layer**: `com.example.lovyn.worker..`
- **Widget Layer**: `com.example.lovyn.widget..`
- **Sync Layer**: `com.example.lovyn.sync..`
- **Notification Layer**: `com.example.lovyn.notification..`
- **Network Layer**: `com.example.lovyn.network..`

## Enforcement

All rules are enforced by `ArchitectureLayerTest.kt` via Konsist. Run `./gradlew testDebugUnitTest --tests "*ArchitectureLayerTest*"` to verify.

### UI & ViewModel
- **L001**: UI → ViewModel ✅ (via `viewModel()` / constructor)
- **L002**: UI → Repository ❌ (must go through ViewModel)
- **L003**: UI → DataSource ❌ (direct DAO/entity access forbidden)
- **L004**: UI → Worker ❌ (must enqueue via WorkManager only)
- **L005**: UI → Util ✅
- **L006**: ViewModel → Repository ✅ (via interface only)
- **L007**: ViewModel → DataSource ❌ (must go through Repository)
- **L008**: ViewModel → Worker ❌ (must go through Repository)
- **L009**: ViewModel → Util ✅
- **L010**: ViewModel → UI ❌ (ViewModels must not import UI composables)

### Repository
- **L011**: Repository → DataSource ✅ (via interface only)
- **L012**: Repository → Worker ❌ (use IWorkerEnqueuer interface)
- **L013**: Repository → Widget ❌ (use IWidgetUpdater interface)
- **L014**: Repository → UI ❌ (Clean Architecture violation)
- **L015**: Repository → ViewModel ❌ (must not depend on outer layer)
- **L016**: Repository → Network ✅ (via HttpClientProvider)
- **L017**: Repository → Util ✅ (for pure utility functions)
- **L018**: DataSource → Repository ❌ (DataSource must be innermost)
- **L019**: DataSource → Any outer layer ❌

### Worker / Sync / Notification / Widget
- **L020**: Worker → DataSource ✅ (access DB directly)
- **L021**: Worker → Repository ❌ (access data directly)
- **L022**: Worker → UI ❌
- **L023**: Sync → DataSource ✅
- **L024**: Sync → Repository ❌
- **L025**: Sync → Widget ❌ (use IWidgetUpdater)
- **L026**: Notification → DataSource ✅
- **L027**: Notification → Any outer layer ❌
- **L028**: Widget → DataSource ✅
- **L029**: Widget → Repository ❌

### Utility
- **L030**: Util → DataSource ❌ (must be pure functions only)
