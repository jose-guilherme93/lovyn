# Lovyn Architecture Map

This document maps the packages, classes, and architectural layers of the Lovyn project. AI agents must check this file to find existing components instead of performing broad codebase searches.

---

## 🚀 App Lifecycle & Entry Points

- [MainActivity](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/MainActivity.kt): The main Activity. Initializes edge-to-edge screens.
- [LovynApplication](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/LovynApplication.kt): App class initializing dependency providers, database, and work managers.
- [ShareActivity](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/ShareActivity.kt): Activity for handling external content share intents.

---

## 🗺 Navigation & Layout Containers

- [MainScreen](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/MainScreen.kt): Root Compose layout with navigation bar/drawer and core scaffold.
- [LovynNavGraph](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/LovynNavGraph.kt): Graph definition managing destinations (Chat, Feed, Calendar, Settings, Map, Custom Camera, etc.).

---

## 🎨 UI Screens & ViewModels

| Screen / Feature | Compose Screen Path | ViewModel Path |
| :--- | :--- | :--- |
| **Home (Pairing)** | [HomeScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/HomeScreen.kt) | [HomeViewModel.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/HomeViewModel.kt) |
| **Pairing Setup** | [PairingScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/PairingScreen.kt) | Shared/HomeViewModel |
| **Chat** | [ChatScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/ChatScreen.kt) <br> [MediaEditorScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/MediaEditorScreen.kt) | [ChatViewModel.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/ChatViewModel.kt) |
| **Chat Profile** | [ChatProfileScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/ChatProfileScreen.kt) | [ChatSettingsViewModel.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/viewmodel/ChatSettingsViewModel.kt) |
| **Feed / Threads** | [FeedScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/FeedScreen.kt) <br> [FeedThreadScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/FeedThreadScreen.kt) | [FeedViewModel.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/FeedViewModel.kt) |
| **Map & Location** | [MapScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/MapScreen.kt) | [MapViewModel.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/MapViewModel.kt) |
| **Calendar & Tasks** | [CalendarScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/CalendarScreen.kt) | [CalendarViewModel.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/CalendarViewModel.kt) |
| **Partner Profile** | [PartnerProfileScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/PartnerProfileScreen.kt) | [PartnerProfileViewModel.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/PartnerProfileViewModel.kt) |
| **Relationship** | - | [RelationshipViewModel.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/RelationshipViewModel.kt) |
| **Settings** | [SettingsScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/SettingsScreen.kt) <br> [BdsmSettingsScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/BdsmSettingsScreen.kt) <br> [ProfileScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/ProfileScreen.kt) | Shared/PartnerProfileViewModel |
| **Camera & Gallery** | [CustomCameraScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/CustomCameraScreen.kt) <br> [ImageGalleryScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/ImageGalleryScreen.kt) | [CameraViewModel.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/viewmodel/CameraViewModel.kt) |
| **System Logs** | [LogsScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/LogsScreen.kt) <br> [DetailedLogsScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/DetailedLogsScreen.kt) | Shared/Logs Screen state |

- **Common Components**: [CommonComponents.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/components/CommonComponents.kt) contains shared composables like custom loading, error dialogs, etc.
- **Theme**: [Theme.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/theme/Theme.kt), [Color.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/theme/Color.kt), [Type.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/theme/Type.kt) (M3 configuration).

---

## 🗄 Data Layer (Room & Models)

### Core Models
- [User](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/model/User.kt): User information.
- [Couple](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/model/Couple.kt): Couple pairing entities.
- [Message](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/model/Message.kt): Chat message model.
- [CalendarTask](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/model/CalendarTask.kt): Tasks model.
- [SyncModels](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/model/SyncModels.kt): Sync protocol models.

### Room Database
- Database provider and definition: [AppDatabase.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/AppDatabase.kt) & [DatabaseProvider.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/DatabaseProvider.kt)

| Entity Class | Dao Interface | Description |
| :--- | :--- | :--- |
| [MessageEntity](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/entity/MessageEntity.kt) | [MessageDao](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/dao/MessageDao.kt) | Chat messages |
| [CalendarTaskEntity](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/entity/CalendarTaskEntity.kt) | [CalendarTaskDao](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/dao/CalendarTaskDao.kt) | Calendar tasks and plans |
| [FeedPostEntity](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/entity/FeedPostEntity.kt) | [FeedPostDao](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/dao/FeedPostDao.kt) | Shared posts feed |
| [SettingsEntity](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/entity/SettingsEntity.kt) | [SettingsDao](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/dao/SettingsDao.kt) | App preferences |
| [ChatSettings](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/entity/ChatSettings.kt) | [ChatSettingsDao](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/dao/ChatSettingsDao.kt) | Specific Chat Customization |
| [StatusLogEntity](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/entity/StatusLogEntity.kt) | [StatusLogDao](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/dao/StatusLogDao.kt) | User status activity log |
| [AppLogEntity](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/entity/AppLogEntity.kt) | [AppLogDao](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/dao/AppLogDao.kt) | System and diagnostic logs |
| [PlaceEntity](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/entity/PlaceEntity.kt) | [PlaceDao](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/dao/PlaceDao.kt) | Geofenced places |
| [GeocodeCacheEntity](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/entity/GeocodeCacheEntity.kt) | [GeocodeCacheDao](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/dao/GeocodeCacheDao.kt) | Reverse geocode address cache |

---

## 🔗 Types & Converters
- [Converters](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/local/Converters.kt): Room `@TypeConverter` for advanced types.

---

## 🔀 Repository Layer
Implements MVVM separation and exposes Clean architecture interfaces to ViewModels. Contains:
- [RepositoryProvider](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/repository/RepositoryProvider.kt): Single access point to all repositories.
- **Chat**: [IChatRepository](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/repository/IChatRepository.kt) -> [LocalChatRepository](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/repository/LocalChatRepository.kt) / [MockChatRepository](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/repository/MockChatRepository.kt)
- **User**: [IUserRepository](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/repository/IUserRepository.kt) -> [LocalUserRepository](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/repository/LocalUserRepository.kt) / [MockUserRepository](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/repository/MockUserRepository.kt)
- **Calendar**: [ICalendarRepository](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/repository/ICalendarRepository.kt) -> [LocalCalendarRepository](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/repository/LocalCalendarRepository.kt)
- **Settings**: [SettingsRepository](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/repository/SettingsRepository.kt)
- **Log**: [ILogRepository](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/repository/ILogRepository.kt) -> [LogRepositoryImpl](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/repository/LogRepositoryImpl.kt)
- **Geocode Cache**: [IGeocodeCacheRepository](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/repository/IGeocodeCacheRepository.kt) -> [GeocodeCacheRepositoryImpl](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/repository/GeocodeCacheRepositoryImpl.kt)
- **Worker Enqueuer**: [IWorkerEnqueuer](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/repository/IWorkerEnqueuer.kt) -> [WorkerEnqueuerImpl](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/worker/WorkerEnqueuerImpl.kt)
- **Widget Updater**: [IWidgetUpdater](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/repository/IWidgetUpdater.kt) -> [WidgetUpdaterImpl](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/widget/WidgetUpdaterImpl.kt)
- **Social / Feed Integration**: [BlueskyRepository](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/data/repository/BlueskyRepository.kt)
- **DI Wiring**: [AppModule](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/di/AppModule.kt) — Hilt/Dagger module providing all repositories and utility interfaces.

---

## ⚙ Background Sync & WorkManager
Background jobs extending `CoroutineWorker`:
- [FileCleanupWorker](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/worker/FileCleanupWorker.kt): Cleans old temporary cached files.
- [SystemLogWorker](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/worker/SystemLogWorker.kt): Rotates system logs to prevent DB swelling.
- [MediaSyncWorker](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/worker/MediaSyncWorker.kt): Syncs media to/from partners.
- [DataIntegrityWorker](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/worker/DataIntegrityWorker.kt): Performs database health checks.
- [MessageSenderWorker](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/worker/MessageSenderWorker.kt): Retries sending messages queue when offline.
- [StatusSyncWorker](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/worker/StatusSyncWorker.kt): Syncs partner online status.

---

## 🔔 Notifications & Broadcasts
- [NotificationHelper](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/notification/NotificationHelper.kt): Channels and layouts management.
- [ReplyReceiver](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/notification/ReplyReceiver.kt): Receiver for inline direct replies from notifications.

---

## 🗺 Network Sync Server & Connection
- [LovynSyncServer](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/sync/LovynSyncServer.kt): Core Ktor client for WebSockets and API synchronization.
- [ConnectivityService](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/sync/ConnectivityService.kt): Network callback monitor.
- [HttpClientProvider](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/network/HttpClientProvider.kt): Shared application-wide lazy singleton Ktor HTTP client.

---

## 🔧 Core Utility Modules
- [Logger](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/util/Logger.kt): Centralized logger saving to DB.
- [FastCache](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/util/FastCache.kt): LRU memory cache for files.
- [MediaUtils](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/util/MediaUtils.kt): Camera output compression and scaling.
- [MapUtils](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/util/MapUtils.kt) & [LocationUtils](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/util/LocationUtils.kt): Map coordinates rendering.

---

## 📱 App Widgets
- [LovynWidget](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/widget/LovynWidget.kt): App widget utilizing Jetpack Glance.
- [LovynWidgetReceiver](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/widget/LovynWidgetReceiver.kt): Receiver for widget update actions.
