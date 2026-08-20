package com.example.lovyn.specs.audit

/**
 * Machine-readable violation register for the codebase architecture audit.
 * This is for documentation and automated check reference.
 */
object AuditReport {
    val violations = listOf(
        Violation("V001", "ViewModels depending directly on DAOs"),
        Violation("V002", "Circular dependency: LocalChatRepository -> MessageSenderWorker -> LocalChatRepository"),
        Violation("V003", "Circular dependency: LocalUserRepository -> LovynWidget -> LocalUserRepository"),
        Violation("V004", "Circular dependency: LovynSyncServer -> LovynWidget -> LovynSyncServer"),
        Violation("V005", "Data-loss risk: fallbackToDestructiveMigration() in DatabaseProvider"),
        Violation("V006", "Utility layer violations: Logger.kt and GeocoderUtils.kt depending on DAOs"),
        Violation("V007", "Missing Repository unit tests"),
        Violation("V008", "UI layer depending on Data layer entities (indirectly via some ViewModels)"),
        Violation("V009", "Direct use of Room annotations in Repository interfaces (if any)"),
        Violation("V010", "Inconsistent DI patterns (RepositoryProvider vs manual instantiation)")
    )

    data class Violation(val id: String, val description: String)
}
