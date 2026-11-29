package io.github.emilshain.spliit.ui.groups

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import io.github.emilshain.spliit.domain.GroupFormDraft
import io.github.emilshain.spliit.ui.FakeSpliitServer
import io.github.emilshain.spliit.ui.theme.SpliitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The create form's first job: refuse an empty group here, next to the field, instead of sending
 * a request the server would reject.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class CreateGroupSheetTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun savingWithNoName_showsTheProblemAndCallsNothing() {
        val server = FakeSpliitServer()
        val container = server.container()
        var created = false

        compose.setContent {
            SpliitTheme {
                CreateGroupSheet(
                    container = container,
                    defaultInstanceUrl = "https://spliit.app",
                    onDismiss = {},
                    onSaved = { created = true },
                )
            }
        }

        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("Create").fetchSemanticsNodes().isNotEmpty()
        }

        // Nothing has been attempted yet, so no error is showing.
        compose.onNodeWithText(GroupFormDraft.Problem.NameTooShort.message).assertDoesNotExist()

        compose.onNodeWithText("Create").performClick()

        compose.onNodeWithText(GroupFormDraft.Problem.NameTooShort.message).assertIsDisplayed()
        assertFalse("a group must not be reported created", created)
        assertEquals("the form must not reach the server", 0, server.callsTo("groups.create"))
    }

    @Test
    fun creatingOnHttps_asksNothingAndCreates() {
        val server = FakeSpliitServer()
        server.answer("groups.create", """{"groupId":"group-1"}""")
        val container = server.container()
        var created = false

        compose.setContent {
            SpliitTheme {
                CreateGroupSheet(
                    container = container,
                    defaultInstanceUrl = "https://spliit.app",
                    onDismiss = {},
                    onSaved = { created = true },
                )
            }
        }

        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("Create").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasSetTextAction() and hasText("Group name")).performTextInput("Trip")
        compose.onNodeWithText("Create").performClick()

        compose.waitUntil(TIMEOUT) { created }
        compose.onNodeWithText("Unencrypted connection").assertDoesNotExist()
        assertEquals(1, server.callsTo("groups.create"))
    }

    @Test
    fun creatingOnPlainHttp_asksOnceBeforeSendingAnything() {
        val server = FakeSpliitServer()
        server.answer("groups.create", """{"groupId":"group-1"}""")
        val container = server.container()
        var created = false

        compose.setContent {
            SpliitTheme {
                CreateGroupSheet(
                    container = container,
                    defaultInstanceUrl = "http://10.0.2.2:8790",
                    onDismiss = {},
                    onSaved = { created = true },
                )
            }
        }

        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("Create").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasSetTextAction() and hasText("Group name")).performTextInput("Trip")
        compose.onNodeWithText("Create").performClick()

        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("Unencrypted connection").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals("nothing may be sent before the choice", 0, server.callsTo("groups.create"))

        compose.onNodeWithText("Continue").performClick()

        compose.waitUntil(TIMEOUT) { created }
        assertEquals(1, server.callsTo("groups.create"))
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
