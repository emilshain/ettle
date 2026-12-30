package io.github.emilshain.ettle.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.emilshain.ettle.data.model.SplitMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExpenseOutboxTest {

    private lateinit var context: Context

    @Before
    fun clearOutbox() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "expense-outbox.json").delete()
    }

    private fun pending(
        key: String,
        groupId: String = "g1",
        kind: PendingExpense.Kind = PendingExpense.Kind.CREATE,
        title: String = "Taxi",
        amount: Int = 1000,
        valuesJson: String = "{\"title\":\"$title\",\"amount\":$amount}",
    ) = PendingExpense(
        key = key,
        groupId = groupId,
        kind = kind,
        valuesJson = valuesJson,
        title = title,
        amount = amount,
        paidById = "p1",
        paidFor = listOf(PendingExpense.PaidFor("p1", 100)),
        splitMode = SplitMode.EVENLY,
        queuedAtEpochMillis = 100,
    )

    @Test
    fun `waiting changes survive a new outbox instance`() = runBlocking {
        val first = ExpenseOutbox(context)
        first.put(pending("w1", title = "Ferry"))

        val second = ExpenseOutbox(context)
        val loaded = second.forGroup("g1").single()
        assertEquals("w1", loaded.key)
        assertEquals("Ferry", loaded.title)
        assertEquals(1000, loaded.amount)
    }

    @Test
    fun `groups with the same expense id stay apart`() = runBlocking {
        val outbox = ExpenseOutbox(context)
        outbox.put(pending("same", groupId = "g1", title = "First"))
        outbox.put(pending("same", groupId = "g2", kind = PendingExpense.Kind.UPDATE, title = "Second"))

        assertEquals(listOf("First"), outbox.forGroup("g1").map { it.title })
        assertEquals(listOf("Second"), outbox.forGroup("g2").map { it.title })
    }

    @Test
    fun `removeIfCurrent keeps a newer edit saved while the old one is sent`() = runBlocking {
        val outbox = ExpenseOutbox(context)
        val old = pending("e1", kind = PendingExpense.Kind.UPDATE, title = "Taxi")
        val newer = pending("e1", kind = PendingExpense.Kind.UPDATE, title = "Taxi to airport")
        outbox.put(old)
        outbox.put(newer)

        outbox.removeIfCurrent(old)

        val left = outbox.forGroup("g1").single()
        assertEquals("Taxi to airport", left.title)
    }

    @Test
    fun `removeIfCurrent removes the exact change that was sent`() = runBlocking {
        val outbox = ExpenseOutbox(context)
        val sent = pending("w1")
        outbox.put(sent)

        outbox.removeIfCurrent(sent)

        assertTrue(outbox.forGroup("g1").isEmpty())
    }

    @Test
    fun `settleCreate turns a newer edit into an update over the sent row`() = runBlocking {
        val outbox = ExpenseOutbox(context)
        val sent = pending("w1", title = "Taxi", amount = 1000)
        val newer = pending("w1", title = "Taxi to airport", amount = 1200)
        outbox.put(newer)

        outbox.settleCreate(sent)

        val waiting = outbox.forGroup("g1").single()
        assertEquals(PendingExpense.Kind.UPDATE, waiting.kind)
        assertEquals("Taxi to airport", waiting.title)
        assertEquals(1200, waiting.amount)
        assertNotNull(waiting.base)
        assertEquals("Taxi", waiting.base?.title)
        assertEquals(1000, waiting.base?.amount)
    }

    @Test
    fun `settleCreate forgets an unchanged create`() = runBlocking {
        val outbox = ExpenseOutbox(context)
        val sent = pending("w1")
        outbox.put(sent)

        outbox.settleCreate(sent)

        assertTrue(outbox.forGroup("g1").isEmpty())
    }

    @Test
    fun `rekey moves a waiting create and its newer edit to the fresh id`() = runBlocking {
        val outbox = ExpenseOutbox(context)
        val old = pending("taken", title = "Taxi")
        outbox.put(pending("taken", title = "Taxi to airport"))
        outbox.put(pending("other", title = "Coffee"))

        outbox.rekey(old, "fresh")

        val rows = outbox.forGroup("g1")
        assertEquals(listOf("fresh", "other"), rows.map { it.key })
        assertEquals("Taxi to airport", rows.first().title)
    }

    @Test
    fun `a damaged outbox file reads as empty instead of crashing`() = runBlocking {
        File(context.filesDir, "expense-outbox.json").writeText("{not json")
        val outbox = ExpenseOutbox(context)

        assertTrue(outbox.all().isEmpty())
        outbox.put(pending("w1"))
        assertEquals(1, outbox.all().size)
    }

    @Test
    fun `forget removes every change of one group only`() = runBlocking {
        val outbox = ExpenseOutbox(context)
        outbox.put(pending("a", groupId = "g1"))
        outbox.put(pending("b", groupId = "g2"))

        outbox.forget("g1")

        assertNull(outbox.forGroup("g1").firstOrNull())
        assertEquals(1, outbox.forGroup("g2").size)
    }
}
