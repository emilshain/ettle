package io.github.emilshain.ettle.ui.groups

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import io.github.emilshain.ettle.data.local.RecentGroup
import io.github.emilshain.ettle.ui.FakeSpliitServer
import io.github.emilshain.ettle.ui.seedGroups
import io.github.emilshain.ettle.ui.theme.SpliitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Swiping a group into another section, all the way through.
 *
 * The row leaves by height and grows back at its new place, and the whole of that has to run
 * without the app falling over: a height that overshoots its target is a negative size, which
 * Compose throws on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class GroupSwipeTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun swipingAGroupIntoArchived_landsInTheArchivedSection() {
        val server = FakeSpliitServer()
        server.answer("groups.list", """{"groups":[]}""")
        val container = server.container()
        seedGroups(
            container.recentGroups,
            RecentGroup(groupId = "g-a", groupName = "Alpha"),
            RecentGroup(groupId = "g-b", groupName = "Beta"),
        )

        compose.setContent {
            SpliitTheme {
                GroupsListScreen(
                    container = container,
                    onOpenGroup = {},
                    onEditGroup = {},
                    onOpenSettings = {},
                )
            }
        }

        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("Alpha").fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText("Alpha").performTouchInput { swipeLeft() }

        // Through the collapse, the move and the growth at the other end.
        compose.mainClock.advanceTimeBy(3_000L)
        compose.waitForIdle()

        // It landed in the archive, which is shut: the heading says so, the group is put away.
        compose.onNodeWithText("Archived").assertIsDisplayed()
        compose.onNodeWithText("Alpha").assertDoesNotExist()

        compose.onNodeWithText("Archived").performClick()
        compose.mainClock.advanceTimeBy(1_000L)
        compose.waitForIdle()

        compose.onNodeWithText("Alpha").assertIsDisplayed()
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
