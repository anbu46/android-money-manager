package dev.nila.money

import android.graphics.Bitmap
import android.os.Looper
import org.robolectric.Shadows.shadowOf
import androidx.compose.ui.semantics.SemanticsActions
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import dev.nila.money.domain.ThemeChoice
import dev.nila.money.ui.Page
import org.junit.Assert.*
import org.junit.FixMethodOrder
import org.junit.runners.MethodSorters
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@FixMethodOrder(MethodSorters.NAME_ASCENDING)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun open(): MoneyModel {
        val model = ui.runOnIdle { ViewModelProvider(ui.activity)[MoneyModel::class.java] }
        awaitStorage(model)
        checkNotNull(model.ledger)
        return model
    }

    private fun awaitStorage(model: MoneyModel) {
        ui.waitForIdle()
        ui.waitUntil(30_000) {
            shadowOf(Looper.getMainLooper()).idle()
            !model.busy
        }
        ui.waitForIdle()
        assertNull(model.error)
    }

    private fun snapshot(name: String) {
        val folder = System.getenv("NILA_SCREENSHOTS") ?: return
        ui.mainClock.advanceTimeBy(1300)
        ui.waitForIdle()
        val bitmap = ui.runOnIdle {
            val view = ui.activity.window.decorView
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also {
                view.draw(Canvas(it))
            }
        }
        val path = File(folder, "$name.png")
        path.parentFile?.mkdirs()
        path.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    @Test fun amoledPersistsAndFinvuStartsDisconnected() {
        val model = open()
        ui.onNodeWithContentDescription("Settings").performClick()
        ui.onNodeWithText("AMOLED").performClick().assertIsSelected()
        ui.runOnIdle {
            assertEquals(ThemeChoice.AMOLED, model.theme)
            val prefs = ui.activity.getSharedPreferences(dev.nila.money.reminders.PREFS, 0)
            assertEquals("AMOLED", prefs.getString("theme", ""))
        }
        snapshot("settings-amoled")
        ui.onNodeWithContentDescription("Back").performClick()
        snapshot("welcome-amoled")
        ui.onNodeWithText("Bank & SMS").performClick()
        ui.onNodeWithText("Account Aggregator").performClick()
        ui.onNodeWithText("Choose Finvu JSON").assertIsEnabled()
        ui.onNodeWithText("Open Finvu").performScrollTo().assertIsEnabled()
        snapshot("finvu-amoled")
        ui.onNodeWithContentDescription("Back").performClick()
        ui.runOnIdle {
            assertTrue(model.ledger!!.entries.isEmpty())
            assertFalse(model.auto)
            model.nav.setDemo(true)
        }
        snapshot("home-amoled")
        ui.onNodeWithText("Insights").performClick()
        ui.onNodeWithText("Cash flow").assertExists()
        snapshot("insights-amoled")
    }

    @Test fun quickEntryProvidesManualFallback() {
        val model = open()
        ui.runOnIdle { model.setAppearance(ThemeChoice.DARK) }
        ui.onNodeWithText("Bank & SMS").performClick()
        ui.onNodeWithText("Auto-record SMS").assertExists()
        snapshot("quick-entry")
        ui.runOnIdle { assertFalse(model.auto) }
        ui.onNodeWithText("Paste an alert").performClick()
        ui.onNodeWithText("Bank message").performScrollTo().performTextInput("Rs. 350 paid to Marina Cafe via UPI")
        ui.onNodeWithText("Review").performScrollTo().assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)
        ui.onNodeWithText("Review entry").assertExists()
        ui.onNodeWithText("350.00").assertExists()
        ui.onNodeWithContentDescription("Close").performClick()
        ui.runOnIdle { assertTrue(model.ledger!!.entries.isEmpty()) }
    }

    @Test fun sampleIsSeparateAndTabsRender() {
        val model = open()
        ui.runOnIdle { model.setAppearance(ThemeChoice.DARK) }
        val original = model.ledger
        ui.runOnIdle { model.nav.setDemo(true) }
        ui.onNodeWithText("Sample month").assertExists()
        ui.waitForIdle()
        snapshot("home-dark")
        ui.onNodeWithContentDescription("Hide amounts").performClick()
        ui.onNodeWithContentDescription("Show amounts").performClick()
        ui.onNodeWithText("Insights").performClick()
        ui.onNodeWithText("Cash flow").assertExists()
        snapshot("insights-dark")
        ui.onNodeWithText("Budgets").performClick()
        ui.onNodeWithText("Monthly budget").assertExists()
        snapshot("budgets-dark")
        ui.runOnIdle { model.setAppearance(ThemeChoice.LIGHT) }
        ui.onNodeWithText("Activity").performClick()
        ui.onNodeWithText("Lunch at Marina").assertExists()
        snapshot("activity-light")
        ui.onNodeWithText("Home").performClick()
        snapshot("home-light")
        ui.onNodeWithText("Exit preview").performClick()
        ui.runOnIdle {
            assertFalse(model.nav.sample)
            assertEquals(Page.HOME, model.nav.page)
            assertEquals(original, model.ledger)
        }
    }

    @Test fun transactionCanBeSavedFromTheForm() {
        val model = open()
        ui.onNodeWithContentDescription("Add transaction").performClick()
        ui.onNodeWithText("Amount").performTextInput("149.95")
        ui.onNodeWithText("Note or merchant (optional)").performTextInput("Café")
        ui.onNodeWithText("Save transaction").performScrollTo().assertIsEnabled()
            .performSemanticsAction(SemanticsActions.OnClick)
        awaitStorage(model)
        ui.runOnIdle {
            val item = model.ledger!!.entries.single()
            assertEquals(14995L, item.paise)
            assertEquals("Café", item.note)
        }
        ui.onNodeWithText("Café").assertExists()
    }
}
