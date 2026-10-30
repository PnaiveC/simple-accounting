package cn.prologuez.simpleaccounting.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TagRepositoryTest {

    private lateinit var database: SimpleAccountingDatabase
    private lateinit var entries: EntryRepository
    private lateinit var categories: CategoryRepository
    private lateinit var tags: TagRepository

    @Before
    fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SimpleAccountingDatabase::class.java,
        ).build()
        entries = RoomEntryRepository(database.entryDao())
        categories = RoomCategoryRepository(database.categoryDao())
        tags = RoomTagRepository(database.tagDao(), database.entryTagDao())
        categories.ensureSeeded()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `新增标签并给账目保存多个标签`() = runBlocking {
        val tripId = tags.add("出差")
        val mealId = tags.add("聚餐")
        val entryId = entries.add(
            type = cn.prologuez.simpleaccounting.domain.EntryType.EXPENSE,
            amountCents = 10_000L,
            categoryId = categories.categoriesOf(
                cn.prologuez.simpleaccounting.domain.EntryType.EXPENSE,
            ).first().id,
            occurredOn = LocalDate.of(2026, 10, 30),
        )

        tags.replaceEntryTags(entryId, setOf(tripId, mealId))

        assertEquals(setOf(tripId, mealId), tags.tagIdsForEntry(entryId))
        assertEquals(
            setOf(tripId, mealId),
            tags.observeLinksBetween(
                LocalDate.of(2026, 10, 1).toEpochDay(),
                LocalDate.of(2026, 10, 31).toEpochDay(),
            ).first().map { it.tagId }.toSet(),
        )
    }

    @Test
    fun `删除标签采用归档且历史关联仍在`() = runBlocking {
        val tagId = tags.add("出差")
        val entryId = entries.add(
            type = cn.prologuez.simpleaccounting.domain.EntryType.EXPENSE,
            amountCents = 100L,
            categoryId = categories.categoriesOf(
                cn.prologuez.simpleaccounting.domain.EntryType.EXPENSE,
            ).first().id,
            occurredOn = LocalDate.of(2026, 10, 30),
        )
        tags.replaceEntryTags(entryId, setOf(tagId))

        tags.archive(tagId)

        assertTrue(tags.getAllIncludingArchived().first { it.id == tagId }.isArchived)
        assertEquals(setOf(tagId), tags.tagIdsForEntry(entryId))
        assertEquals(tagId, tags.add("出差"))
    }

    @Test
    fun `删除账目时关联标签自动清理`() = runBlocking {
        val tagId = tags.add("出差")
        val entryId = entries.add(
            type = cn.prologuez.simpleaccounting.domain.EntryType.EXPENSE,
            amountCents = 100L,
            categoryId = categories.categoriesOf(
                cn.prologuez.simpleaccounting.domain.EntryType.EXPENSE,
            ).first().id,
            occurredOn = LocalDate.of(2026, 10, 30),
        )
        tags.replaceEntryTags(entryId, setOf(tagId))

        entries.delete(entryId)

        assertTrue(tags.tagIdsForEntry(entryId).isEmpty())
    }
}
