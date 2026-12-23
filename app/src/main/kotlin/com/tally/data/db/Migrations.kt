package com.tally.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Schema 1 to 2: adds the nullable `myShare` column to `transactions`.
 *
 * The change only adds a column. No row is changed, moved or deleted. Every
 * existing transaction gets `myShare = NULL`, which means "the whole amount is
 * mine", so all old totals stay the same.
 */
val MIGRATION_1_2: Migration =
    object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `myShare` INTEGER")
        }
    }

/**
 * Schema 2 to 3: adds the nullable foreign-currency columns to `transactions`.
 * Existing rows are GBP, so all three stay null and nothing else changes.
 */
val MIGRATION_2_3: Migration =
    object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `originalAmount` INTEGER")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `originalCurrency` TEXT")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `gbpRate` TEXT")
        }
    }

/**
 * Schema 3 to 4: adds the `accounts` and `auto_debits` tables, and the nullable
 * `accountId` column to `transactions`. No row is changed, moved or deleted.
 * Existing payments have no account, so the new column stays null.
 */
val MIGRATION_3_4: Migration =
    object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `accounts` " +
                    "(`id` TEXT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `auto_debits` " +
                    "(`id` TEXT NOT NULL, `name` TEXT NOT NULL, `amount` INTEGER NOT NULL, `day` INTEGER NOT NULL, " +
                    "`accountId` TEXT, `categoryId` TEXT, `paysCard` INTEGER NOT NULL, `startsOn` INTEGER NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`), " +
                    "FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , " +
                    "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_auto_debits_accountId` ON `auto_debits` (`accountId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_auto_debits_categoryId` ON `auto_debits` (`categoryId`)")
            db.execSQL(
                "ALTER TABLE `transactions` ADD COLUMN `accountId` TEXT " +
                    "REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_accountId` ON `transactions` (`accountId`)")
        }
    }

/** Adds `month` to `auto_debits`, for payments once a year. Existing rows keep null, which means every month. */
val MIGRATION_4_5: Migration =
    object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `auto_debits` ADD COLUMN `month` INTEGER")
        }
    }

/** Every migration, in order. `TallyDatabase` must never fall back to a destructive reset. */
val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
