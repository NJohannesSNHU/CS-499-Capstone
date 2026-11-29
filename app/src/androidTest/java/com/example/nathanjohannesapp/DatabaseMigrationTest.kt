
package com.example.nathanjohannesapp

import android.content.Context
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * CS 499 - Enhancement Three: Databases
 *
 * Verifies non-destructive migration from the
 * original version 1 database to version 2.
 */
@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {

    private lateinit var context: Context
    private lateinit var db: DatabaseHelper

    companion object {
        private const val TEST_DB = "InventoryMigrationTestDB"
    }

    // Recreate the original version 1 database.
    @Before
    fun setUp() {

        context = InstrumentationRegistry
            .getInstrumentation()
            .targetContext

        context.deleteDatabase(TEST_DB)

        val legacyDb = context.openOrCreateDatabase(
            TEST_DB,
            Context.MODE_PRIVATE,
            null
        )

        try {

            // Original users table.
            legacyDb.execSQL(
                """
                CREATE TABLE users (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    username TEXT UNIQUE,
                    password TEXT
                )
                """.trimIndent()
            )

            // Original inventory table.
            legacyDb.execSQL(
                """
                CREATE TABLE inventory (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    item_name TEXT,
                    quantity INTEGER
                )
                """.trimIndent()
            )

            // Create a valid legacy account.
            val validUser = ContentValues().apply {
                put("id", 1)
                put("username", "LegacyUser")
                put("password", "LegacyPassword123")
            }

            legacyDb.insertOrThrow(
                "users",
                null,
                validUser
            )

            // Create an invalid legacy account.
            val invalidUser = ContentValues().apply {
                put("id", 2)
                put("username", "InvalidLegacyUser")
                put("password", "")
            }

            legacyDb.insertOrThrow(
                "users",
                null,
                invalidUser
            )

            // Create an original inventory record.
            val item = ContentValues().apply {
                put("id", 22)
                put("item_name", "Hammer")
                put("quantity", 10)
            }

            legacyDb.insertOrThrow(
                "inventory",
                null,
                item
            )

            // Mark the database as version 1.
            legacyDb.version = 1

        } finally {

            legacyDb.close()
        }

        // Opening this helper triggers migration.
        db = DatabaseHelper(context, TEST_DB)
    }

    // Remove only the isolated migration database.
    @After
    fun tearDown() {

        if (::db.isInitialized) {
            db.close()
        }

        context.deleteDatabase(TEST_DB)
    }

    // Test 1: Verify database version upgrade.
    @Test
    fun migration_upgradesDatabaseVersion() {

        val database = db.writableDatabase

        assertEquals(2, database.version)
    }

    // Test 2: Verify existing accounts remain usable.
    @Test
    fun migration_preservesValidUserCredentials() {

        val userId = db.authenticateUser(
            "LegacyUser",
            "LegacyPassword123"
        )

        assertEquals(1, userId)
    }

    // Test 3: Verify plaintext passwords are removed.
    @Test
    fun migration_replacesPlaintextPasswords() {

        val database = db.readableDatabase

        val columns = mutableListOf<String>()

        database.rawQuery(
            "PRAGMA table_info('users')",
            null
        ).use { cursor ->

            val nameIndex =
                cursor.getColumnIndexOrThrow("name")

            while (cursor.moveToNext()) {

                columns.add(
                    cursor.getString(nameIndex)
                )
            }
        }

        assertFalse(columns.contains("password"))
        assertTrue(columns.contains("password_hash"))
        assertTrue(columns.contains("password_salt"))

        database.rawQuery(
            """
            SELECT password_hash, password_salt
            FROM users
            WHERE id = ?
            """.trimIndent(),
            arrayOf("1")
        ).use { cursor ->

            assertTrue(cursor.moveToFirst())

            assertEquals(32, cursor.getBlob(0).size)
            assertEquals(16, cursor.getBlob(1).size)
        }

        // Verify the old plaintext user table is gone.
        database.rawQuery(
            """
            SELECT name FROM sqlite_master
            WHERE type = 'table'
            AND name = 'legacy_users'
            """.trimIndent(),
            null
        ).use { cursor ->

            assertFalse(cursor.moveToFirst())
        }
    }

    // Test 4: Verify original inventory is preserved.
    @Test
    fun migration_preservesLegacyInventory() {

        val database = db.readableDatabase

        database.rawQuery(
            """
            SELECT id, item_name, quantity
            FROM legacy_inventory
            """.trimIndent(),
            null
        ).use { cursor ->

            assertEquals(1, cursor.count)
            assertTrue(cursor.moveToFirst())

            assertEquals(22, cursor.getInt(0))
            assertEquals("Hammer", cursor.getString(1))
            assertEquals(10, cursor.getInt(2))
        }

        // Legacy records must not be assigned
        // to a user without verified ownership.
        assertTrue(db.getAllItems(1).isEmpty())
    }

    // Test 5: Verify malformed legacy accounts
    // do not cause migration failure.
    @Test
    fun migration_handlesEmptyLegacyPassword() {

        val database = db.readableDatabase

        database.rawQuery(
            """
            SELECT id, password_hash, password_salt
            FROM users
            WHERE username = ?
            """.trimIndent(),
            arrayOf("InvalidLegacyUser")
        ).use { cursor ->

            assertTrue(cursor.moveToFirst())

            assertEquals(2, cursor.getInt(0))
            assertEquals(32, cursor.getBlob(1).size)
            assertEquals(16, cursor.getBlob(2).size)
        }

        // The invalid account should not authenticate
        // using a supplied nonempty password.
        assertEquals(
            -1,
            db.authenticateUser(
                "InvalidLegacyUser",
                "TestPassword123"
            )
        )
    }

    // Test 6: Verify relational integrity and
    // foreign key enforcement after migration.
    @Test
    fun migration_maintainsForeignKeyIntegrity() {

        val database = db.writableDatabase

        database.rawQuery(
            "PRAGMA foreign_key_check",
            null
        ).use { cursor ->

            assertFalse(cursor.moveToFirst())
        }

        database.rawQuery(
            "PRAGMA foreign_keys",
            null
        ).use { cursor ->

            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }

        // A valid migrated user can own inventory.
        assertTrue(
            db.insertItem(1, "Screwdriver", 5)
        )

        // A nonexistent user cannot own inventory.
        assertFalse(
            db.insertItem(99999, "InvalidItem", 5)
        )
    }
}
