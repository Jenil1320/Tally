package com.tally.data.db

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.tally.data.db.entity.CategoryEntity
import com.tally.data.db.entity.TransactionEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The import's insert-only write against a real Room database. Instrumented. */
@RunWith(AndroidJUnit4::class)
class BackupDaoTest {
    private lateinit var database: TallyDatabase
    private lateinit var dao: com.tally.data.db.dao.BackupDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, TallyDatabase::class.java).build()
        dao = database.backupDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private val food = CategoryEntity("c1", "Eating out", 1, true, 1)

    private fun row(
        id: String,
        amount: Long = 485,
        categoryId: String? = "c1",
    ) = TransactionEntity(
        id = id,
        amount = amount,
        merchant = "Coffee",
        note = null,
        categoryId = categoryId,
        occurredAt = 1,
        createdAt = 1,
        source = "MANUAL",
        smsRaw = null,
        deletedAt = null,
        originalAmount = 1_250,
        originalCurrency = "EUR",
        gbpRate = "0.8345",
    )

    @Test
    fun addsNewRowsAndKeepsStoredOnes() =
        runTest {
            dao.addMissing(listOf(food), emptyList(), emptyList(), listOf(row("a", amount = 100)))
            dao.addMissing(listOf(food.copy(name = "Changed")), emptyList(), emptyList(), listOf(row("a", amount = 999), row("b")))

            assertThat(dao.allTransactions()).containsExactly(row("a", amount = 100), row("b"))
            assertThat(dao.allCategories()).containsExactly(food)
        }

    @Test
    fun anErrorAddsNothing() =
        runTest {
            val failure =
                runCatching { dao.addMissing(listOf(food), emptyList(), emptyList(), listOf(row("a"), row("b", categoryId = "missing"))) }

            assertThat(failure.exceptionOrNull()).isInstanceOf(SQLiteConstraintException::class.java)
            assertThat(dao.allTransactions()).isEmpty()
            assertThat(dao.allCategories()).isEmpty()
        }
}
