package com.example.nathanjohannesapp

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.database.sqlite.SQLiteConstraintException

/**
 * CS 499 - Enhancement Three: Databases
 *
 * Implements relational database design, secure authentication,
 * user-specific inventory, database constraints, indexing,
 * and non-destructive database migration.
 */

class DatabaseHelper @JvmOverloads constructor(
    context: Context,
    databaseName: String = DATABASE_NAME
    ) :
    SQLiteOpenHelper(
        context,
        databaseName,
        null,
        DATABASE_VERSION
    ) {

    companion object {
        private const val DATABASE_NAME = "InventoryDB"
        private const val DATABASE_VERSION = 2
    }

    // Enable foreign key enforcement.
    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    // Create the enhanced database.
    override fun onCreate(db: SQLiteDatabase) {
        createUsersTable(db)
        createInventoryTable(db)
        createIndexes(db)
    }

    // Create the secure users table.
    private fun createUsersTable(db: SQLiteDatabase) {

        db.execSQL(
            """
            CREATE TABLE users (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                username TEXT NOT NULL UNIQUE,
                password_hash BLOB NOT NULL,
                password_salt BLOB NOT NULL
            )
            """.trimIndent()
        )
    }

    // Create the relational inventory table.
    private fun createInventoryTable(db: SQLiteDatabase) {

        db.execSQL(
            """
            CREATE TABLE inventory (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                user_id INTEGER NOT NULL,
                item_name TEXT COLLATE NOCASE NOT NULL
                    CHECK(length(trim(item_name)) BETWEEN 1 AND 50),
                quantity INTEGER NOT NULL
                    CHECK(typeof(quantity) = 'integer'
                    AND quantity BETWEEN 0 AND 2147483647),

                FOREIGN KEY(user_id)
                    REFERENCES users(id)
                    ON DELETE CASCADE,

                UNIQUE(user_id, item_name)
            )
            """.trimIndent()
        )
    }

    // Create indexes for efficient inventory queries.
    private fun createIndexes(db: SQLiteDatabase) {

        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS
                idx_inventory_user_quantity
            ON inventory(user_id, quantity)
            """.trimIndent()
        )
    }

    /**
     * Upgrade the database without discarding existing records.
     *
     * SQLiteOpenHelper automatically executes onUpgrade()
     * inside a transaction. A failed migration is rolled back.
     */
    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {

        if (oldVersion == 1 && newVersion == 2) {
            migrateVersionOneToTwo(db)
        } else {
            throw IllegalStateException(
                "Unsupported database migration: " +
                        "$oldVersion to $newVersion"
            )
        }
    }

    // Migrate the original database to version 2.
    private fun migrateVersionOneToTwo(
        db: SQLiteDatabase
    ) {

        // Preserve the original tables during migration.
        db.execSQL(
            "ALTER TABLE users RENAME TO legacy_users"
        )

        db.execSQL(
            "ALTER TABLE inventory RENAME TO legacy_inventory"
        )

        // Reduce residual plaintext data in deleted SQLite pages.
        db.rawQuery("PRAGMA secure_delete = ON", null).use { cursor ->
            cursor.moveToFirst()
        }

        // Create the enhanced database structure.
        createUsersTable(db)
        createInventoryTable(db)
        createIndexes(db)

        // Migrate existing accounts to secure password storage.
        db.rawQuery(
            "SELECT id, username, password FROM legacy_users",
            null
        ).use { cursor ->

            while (cursor.moveToNext()) {

                val id = cursor.getInt(0)
                val username = cursor.getString(1)
                    ?: "legacy_user_$id"

                val password = cursor.getString(2)

                val salt = PasswordHasher.generateSalt()

                // Preserve invalid legacy accounts without allowing login.
                val hash = if (password.isNullOrBlank()) {

                    // Generate an inaccessible random password hash.
                    ByteArray(32).also {
                        java.security.SecureRandom().nextBytes(it)
                    }

                } else {

                    PasswordHasher.hashPassword(
                        password,
                        salt
                    )
                }

                val values = ContentValues().apply {
                    put("id", id)
                    put("username", username)
                    put("password_hash", hash)
                    put("password_salt", salt)
                }

                db.insertOrThrow(
                    "users",
                    null,
                    values
                )
            }
        }

        // Verify relational integrity before completing migration.
        db.rawQuery(
            "PRAGMA foreign_key_check",
            null
        ).use { cursor ->

            if (cursor.moveToFirst()) {
                throw IllegalStateException(
                    "Database migration failed integrity check."
                )
            }
        }

        // Remove the old plaintext password table.
        db.execSQL("DROP TABLE legacy_users")

        // legacy_inventory is intentionally retained.
        // Original records do not have verified user ownership.
    }

    /**
     * Register a new user with a salted password hash.
     */
    fun insertUser(
        username: String,
        password: String
    ): Boolean {

        if (username.isBlank() || password.isBlank()) {
            return false
        }

        val salt = PasswordHasher.generateSalt()

        val hash = PasswordHasher.hashPassword(
            password,
            salt
        )

        val values = ContentValues().apply {
            put("username", username.trim())
            put("password_hash", hash)
            put("password_salt", salt)
        }

        return try {

            writableDatabase.insertOrThrow(
                "users",
                null,
                values
            ) != -1L

        } catch (e: SQLiteConstraintException) {
            false
        }
    }

    /**
     * Authenticate a user and return their unique user ID.
     *
     * Returns -1 when authentication fails.
     */
    fun authenticateUser(
        username: String,
        password: String
    ): Int {

        val db = readableDatabase

        db.rawQuery(
            """
            SELECT id, password_hash, password_salt
            FROM users
            WHERE username = ?
            """.trimIndent(),
            arrayOf(username)
        ).use { cursor ->

            if (cursor.moveToFirst()) {

                val userId = cursor.getInt(0)
                val storedHash = cursor.getBlob(1)
                val storedSalt = cursor.getBlob(2)

                val authenticated =
                    PasswordHasher.verifyPassword(
                        password,
                        storedSalt,
                        storedHash
                    )

                if (authenticated) {
                    return userId
                }
            }
        }

        return -1
    }

    // Retain Boolean authentication compatibility.
    fun checkUser(
        username: String,
        password: String
    ): Boolean {

        return authenticateUser(
            username,
            password
        ) != -1
    }

    /**
     * Insert an inventory item for a specific user.
     */
    fun insertItem(
        userId: Int,
        itemName: String,
        quantity: Int
    ): Boolean {

        val values = ContentValues().apply {
            put("user_id", userId)
            put("item_name", itemName.trim())
            put("quantity", quantity)
        }

        return try {

            writableDatabase.insertOrThrow(
                "inventory",
                null,
                values
            ) != -1L

        } catch (e: SQLiteConstraintException) {
            false
        }
    }

    /**
     * Retrieve inventory belonging to a specific user.
     */
    fun getAllItems(
        userId: Int
    ): MutableList<InventoryItem> {

        val list = mutableListOf<InventoryItem>()

        readableDatabase.rawQuery(
            """
            SELECT id, item_name, quantity
            FROM inventory
            WHERE user_id = ?
            ORDER BY id
            """.trimIndent(),
            arrayOf(userId.toString())
        ).use { cursor ->

            while (cursor.moveToNext()) {

                list.add(
                    InventoryItem(
                        cursor.getInt(0),
                        cursor.getString(1),
                        cursor.getInt(2)
                    )
                )
            }
        }

        return list
    }

    /**
     * Find an inventory item using an indexed SQL query.
     */
    fun findItemByName(
        userId: Int,
        itemName: String
    ): InventoryItem? {

        readableDatabase.rawQuery(
            """
            SELECT id, item_name, quantity
            FROM inventory
            WHERE user_id = ?
            AND item_name = ? COLLATE NOCASE
            LIMIT 1
            """.trimIndent(),
            arrayOf(
                userId.toString(),
                itemName.trim()
            )
        ).use { cursor ->

            if (cursor.moveToFirst()) {

                return InventoryItem(
                    cursor.getInt(0),
                    cursor.getString(1),
                    cursor.getInt(2)
                )
            }
        }

        return null
    }

    /**
     * Update an item only when it belongs to the given user.
     */
    fun updateItem(
        userId: Int,
        id: Int,
        quantity: Int
    ): Int {

        val values = ContentValues().apply {
            put("quantity", quantity)
        }

        return try {

            writableDatabase.update(
                "inventory",
                values,
                "id = ? AND user_id = ?",
                arrayOf(
                    id.toString(),
                    userId.toString()
                )
            )

        } catch (e: SQLiteConstraintException) {
            0
        }
    }

    /**
     * Delete an item only when it belongs to the given user.
     */
    fun deleteItem(
        userId: Int,
        id: Int
    ): Int {

        return writableDatabase.delete(
            "inventory",
            "id = ? AND user_id = ?",
            arrayOf(
                id.toString(),
                userId.toString()
            )
        )
    }
}
