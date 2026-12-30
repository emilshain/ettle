package io.github.emilshain.ettle.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.emilshain.ettle.data.model.ExpenseDetails
import io.github.emilshain.ettle.data.model.Group
import io.github.emilshain.ettle.data.model.GroupSummary
import io.github.emilshain.ettle.data.model.Participant
import io.github.emilshain.ettle.data.model.ParticipantCount
import io.github.emilshain.ettle.data.model.SplitMode
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GroupCacheTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun group(id: String) = Group(
        id = id,
        name = "Trip $id",
        currency = "€",
        currencyCode = "EUR",
        createdAt = Instant.parse("2026-01-05T10:00:00Z"),
        participants = listOf(Participant("p1", "Ana"), Participant("p2", "Bruno")),
    )

    private fun detail(id: String) = ExpenseDetails(
        id = id,
        groupId = "g",
        title = "Title $id",
        amount = 1000,
        categoryId = 0,
        expenseDate = Instant.parse("2026-08-13T00:00:00Z"),
        createdAt = Instant.parse("2026-08-13T09:00:00Z"),
        paidById = "p1",
        paidBy = Participant("p1", "Ana"),
        isReimbursement = false,
        splitMode = SplitMode.EVENLY,
    )

    @Test
    fun `a snapshot reads back with its details and summaries`() = runBlocking {
        val cache = GroupCache(context)
        val id = "cache-roundtrip"
        cache.save(CachedGroup(group = group(id), savedAtEpochMillis = 42))
        cache.saveDetail(id, detail("e1"))
        cache.saveSummaries(
            mapOf(
                id to GroupSummary(
                    id = id,
                    name = "Trip",
                    currency = "€",
                    createdAt = Instant.parse("2026-01-05T10:00:00Z"),
                    count = ParticipantCount(2),
                ),
            ),
        )

        val loaded = cache.load(id)
        assertNotNull(loaded)
        assertEquals("Trip $id", loaded?.group?.name)
        assertEquals(42L, loaded?.savedAtEpochMillis)
        assertEquals(setOf("e1"), loaded?.details?.keys)
        assertEquals(2, cache.loadSummaries()[id]?.participantCount)
    }

    @Test
    fun `unusual group ids never share one cache file`() = runBlocking {
        val cache = GroupCache(context)
        // The old file name turned both of these into the same path.
        cache.save(CachedGroup(group = group("trip/a")))
        cache.save(CachedGroup(group = group("trip_a")))

        assertEquals("Trip trip/a", cache.load("trip/a")?.group?.name)
        assertEquals("Trip trip_a", cache.load("trip_a")?.group?.name)
    }

    @Test
    fun `a damaged snapshot reads as missing`() = runBlocking {
        val cache = GroupCache(context)
        val id = "cache-corrupt"
        File(File(context.cacheDir, "groups"), "$id.json").apply {
            parentFile?.mkdirs()
            writeText("{broken")
        }

        assertNull(cache.load(id))
    }

    @Test
    fun `parallel detail saves keep every detail`() = runBlocking {
        val cache = GroupCache(context)
        val id = "cache-parallel"
        cache.save(CachedGroup(group = group(id)))

        (1..12).map { index ->
            async { cache.saveDetail(id, detail("e$index")) }
        }.awaitAll()

        val loaded = cache.load(id)
        assertEquals((1..12).map { "e$it" }.toSet(), loaded?.details?.keys)
    }
}
