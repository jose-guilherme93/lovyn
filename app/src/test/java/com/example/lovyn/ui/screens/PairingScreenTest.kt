package com.example.lovyn.ui.screens

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import com.example.lovyn.util.PairingLinkBuilder
import io.mockk.mockk
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PairingScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `should show Compartilhar Link button`() {
        val viewModel = mockk<SettingsViewModel>(relaxed = true)
        
        composeTestRule.setContent {
            PairingScreen(
                onPair = { _, _, _ -> },
                viewModel = viewModel
            )
        }

        // This should FAIL until T011 is implemented
        composeTestRule.onNodeWithText("Compartilhar Link").assertIsDisplayed()
    }

    @Test
    fun `should show confirmation dialog when receiving pairing link`() {
        val viewModel = mockk<HomeViewModel>(relaxed = true)
        
        composeTestRule.setContent {
            // Simulated state where a link was scanned/opened
            PairingLinkHandler(
                pairingInfo = PairingLinkBuilder.PairingInfo("LOV-123-456", "100.64.0.5", "Alice"),
                onConfirm = {},
                onDismiss = {},
                homeViewModel = viewModel
            )
        }

        // This should FAIL until T014 is implemented
        composeTestRule.onNodeWithText("Conectar com Alice?").assertIsDisplayed()
    }
}
