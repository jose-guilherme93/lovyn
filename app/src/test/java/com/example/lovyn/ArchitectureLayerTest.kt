package com.example.lovyn

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.architecture.KoArchitectureCreator.assertArchitecture
import com.lemonappdev.konsist.api.architecture.Layer
import com.lemonappdev.konsist.api.architecture.LayerDependencies
import org.junit.Test

class ArchitectureLayerTest {

    @Test
    fun `architecture layers are respected`() {
        Konsist
            .scopeFromProduction()
            .assertArchitecture {
                val ui = Layer("UI", ArchitectureDefinition.UI_PACKAGE)
                val viewModels = Layer("ViewModels", ArchitectureDefinition.VIEWMODEL_PACKAGE)
                val screens = Layer("Screens", ArchitectureDefinition.SCREENS_PACKAGE)
                val repositories = Layer("Repositories", ArchitectureDefinition.REPOSITORY_PACKAGE)
                val dataLocal = Layer("DataLocal", ArchitectureDefinition.DATA_LOCAL_PACKAGE)
                val workers = Layer("Workers", ArchitectureDefinition.WORKER_PACKAGE)
                val widgets = Layer("Widgets", ArchitectureDefinition.WIDGET_PACKAGE)
                val utils = Layer("Utils", ArchitectureDefinition.UTIL_PACKAGE)

                ui.dependsOn(viewModels, screens, utils)
                viewModels.dependsOn(repositories, utils)
                screens.dependsOn(repositories, utils)
                repositories.dependsOn(dataLocal, utils)

                // Enforcement of L001-L030 — all violations resolved
            }
    }

    @Test
    fun `viewmodels should not depend on daos`() {
        Konsist
            .scopeFromProduction()
            .assertArchitecture {
                val viewModels = Layer("ViewModels", ArchitectureDefinition.VIEWMODEL_PACKAGE)
                val daos = Layer("DAOs", ArchitectureDefinition.DAO_PACKAGE)

                viewModels.doesNotDependOn(daos)
            }
    }

    @Test
    fun `repositories should not depend on workers or widgets directly`() {
        Konsist
            .scopeFromProduction()
            .assertArchitecture {
                val repositories = Layer("Repositories", ArchitectureDefinition.REPOSITORY_PACKAGE)
                val workers = Layer("Workers", ArchitectureDefinition.WORKER_PACKAGE)
                val widgets = Layer("Widgets", ArchitectureDefinition.WIDGET_PACKAGE)

                repositories.doesNotDependOn(workers)
                repositories.doesNotDependOn(widgets)
            }
    }
}
