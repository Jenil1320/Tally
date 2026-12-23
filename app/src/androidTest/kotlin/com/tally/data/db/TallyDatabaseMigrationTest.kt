package com.tally.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Walks the schema from version 1 to the current version (ARCHITECTURE §6).
 *
 * Each release adds its `Migration` to `ALL_MIGRATIONS` and a test here, so the
 * chain is always tested end to end. The 1 to 2 test is the data-safety check:
 * it writes rows with the old schema, migrates, and proves every row survived
 * unchanged with `myShare` empty.
 *
 * Instrumented (needs a device/emulator); not run on the JVM unit-test path.
 */
@RunWith(AndroidJUnit4::class)
class TallyDatabaseMigrationTest {
    @get:Rule
    val helper =
        MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            TallyDatabase::class.java,
        )

    @Test
    fun createsSchemaAtVersion1() {
        helper.createDatabase(TEST_DB, 1).close()
    }

    @Test
    fun migration1To2KeepsEveryRowAndLeavesMyShareEmpty() {
        helper.createDatabase(TEST_DB, 1).apply {
            execSQL("INSERT INTO categories (id, name, colorIndex, isSystem, sortOrder) VALUES ('c1', 'Eating out', 1, 1, 1)")
            execSQL(
                "INSERT INTO transactions (id, amount, merchant, note, categoryId, occurredAt, createdAt, source, smsRaw, deletedAt) " +
                    "VALUES ('t1', 3840, 'Dishoom', 'dinner', 'c1', 1000, 1000, 'MANUAL', NULL, NULL)",
            )
            execSQL(
                "INSERT INTO transactions (id, amount, merchant, note, categoryId, occurredAt, createdAt, source, smsRaw, deletedAt) " +
                    "VALUES ('t2', 485, 'Pret', NULL, NULL, 2000, 2000, 'NOTIFICATION', NULL, 5000)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB, 2, true, MIGRATION_1_2)

        db.query("SELECT id, amount, merchant, note, categoryId, occurredAt, source, deletedAt, myShare FROM transactions ORDER BY id")
            .use { cursor ->
                assertThat(cursor.count).isEqualTo(2)

                cursor.moveToFirst()
                assertThat(cursor.getString(0)).isEqualTo("t1")
                assertThat(cursor.getLong(1)).isEqualTo(3840L)
                assertThat(cursor.getString(2)).isEqualTo("Dishoom")
                assertThat(cursor.getString(3)).isEqualTo("dinner")
                assertThat(cursor.getString(4)).isEqualTo("c1")
                assertThat(cursor.getLong(5)).isEqualTo(1000L)
                assertThat(cursor.getString(6)).isEqualTo("MANUAL")
                assertThat(cursor.isNull(7)).isTrue()
                assertThat(cursor.isNull(8)).isTrue()

                cursor.moveToNext()
                assertThat(cursor.getString(0)).isEqualTo("t2")
                assertThat(cursor.getLong(1)).isEqualTo(485L)
                assertThat(cursor.getString(6)).isEqualTo("NOTIFICATION")
                assertThat(cursor.getLong(7)).isEqualTo(5000L)
                assertThat(cursor.isNull(8)).isTrue()
            }
        db.close()
    }

    @Test
    fun migration2To3KeepsEveryRowAndLeavesTheForeignColumnsEmpty() {
        helper.createDatabase(TEST_DB, 2).apply {
            execSQL(
                "INSERT INTO transactions " +
                    "(id, amount, merchant, note, categoryId, occurredAt, createdAt, source, smsRaw, deletedAt, myShare) " +
                    "VALUES ('t1', 3840, 'Dishoom', 'dinner', NULL, 1000, 1000, 'NOTIFICATION', NULL, NULL, 1920)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB, 3, true, MIGRATION_2_3)

        db.query("SELECT amount, merchant, myShare, originalAmount, originalCurrency, gbpRate FROM transactions").use { cursor ->
            assertThat(cursor.count).isEqualTo(1)
            cursor.moveToFirst()
            assertThat(cursor.getLong(0)).isEqualTo(3840L)
            assertThat(cursor.getString(1)).isEqualTo("Dishoom")
            assertThat(cursor.getLong(2)).isEqualTo(1920L)
            assertThat(cursor.isNull(3)).isTrue()
            assertThat(cursor.isNull(4)).isTrue()
            assertThat(cursor.isNull(5)).isTrue()
        }
        db.close()
    }

    @Test
    fun migration3To4KeepsEveryRowAndLeavesTheAccountEmpty() {
        helper.createDatabase(TEST_DB, 3).apply {
            execSQL(
                "INSERT INTO transactions " +
                    "(id, amount, merchant, occurredAt, createdAt, source, originalAmount, originalCurrency, gbpRate) " +
                    "VALUES ('t1', 1043, 'Metro', 1000, 1000, 'NOTIFICATION', 1250, 'EUR', '0.8345')",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB, 4, true, MIGRATION_3_4)

        db.query("SELECT amount, merchant, originalAmount, gbpRate, accountId FROM transactions").use { cursor ->
            assertThat(cursor.count).isEqualTo(1)
            cursor.moveToFirst()
            assertThat(cursor.getLong(0)).isEqualTo(1043L)
            assertThat(cursor.getString(1)).isEqualTo("Metro")
            assertThat(cursor.getLong(2)).isEqualTo(1250L)
            assertThat(cursor.getString(3)).isEqualTo("0.8345")
            assertThat(cursor.isNull(4)).isTrue()
        }
        db.close()
    }

    @Test
    fun migration4To5KeepsAutoDebitsAsMonthly() {
        helper.createDatabase(TEST_DB, 4).apply {
            execSQL(
                "INSERT INTO auto_debits (id, name, amount, day, paysCard, startsOn, createdAt) " +
                    "VALUES ('d1', 'Rent', 145000, 1, 0, 20810, 1000)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB, 5, true, MIGRATION_4_5)

        db.query("SELECT name, amount, day, startsOn, month FROM auto_debits").use { cursor ->
            assertThat(cursor.count).isEqualTo(1)
            cursor.moveToFirst()
            assertThat(cursor.getString(0)).isEqualTo("Rent")
            assertThat(cursor.getLong(1)).isEqualTo(145_000L)
            assertThat(cursor.getInt(2)).isEqualTo(1)
            assertThat(cursor.getLong(3)).isEqualTo(20_810L)
            assertThat(cursor.isNull(4)).isTrue()
        }
        db.close()
    }

    private companion object {
        const val TEST_DB = "tally-migration-test"
    }
}
