package com.example.nathanjohannesapp

import android.content.Context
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
 * Tests authentication, inventory CRUD operations,
 * database constraints, and user data isolation.
 */
@RunWith(AndroidJUnit4::class)
class DatabaseHelperTest {

    private lateinit var context: Context
    private lateinit var db: DatabaseHelper

    companion object {
        private const val TEST_DB = "InventoryTestDB"
    }

    // Create an isolated database before each test.
    @Before
    fun setUp() {

        context = InstrumentationRegistry
            .getInstrumentation()
            .targetContext

        context.deleteDatabase(TEST_DB)

        db = DatabaseHelper(context, TEST_DB)
    }

    // Remove only the test database after each test.
    @After
    fun tearDown() {

        db.close()
        context.deleteDatabase(TEST_DB)
    }

    // Helper method for creating test users.
    private fun createUser(username: String): Int {

        assertTrue(
            db.insertUser(username, "TestPassword123")
        )

        val userId = db.authenticateUser(
            username,
            "TestPassword123"
        )

        assertTrue(userId > 0)

        return userId
    }

    // Test 1: Create a valid user account.
    @Test
    fun insertUser_validCredentials_succeeds() {

        assertTrue(
            db.insertUser("TestUser", "Password123")
        )
    }

    // Test 2: Reject duplicate usernames.
    @Test
    fun insertUser_duplicateUsername_fails() {

        assertTrue(
            db.insertUser("TestUser", "Password123")
        )

        assertFalse(
            db.insertUser("TestUser", "DifferentPassword")
        )
    }

    // Test 3: Reject empty usernames.
    @Test
    fun insertUser_emptyUsername_fails() {

        assertFalse(
            db.insertUser("", "Password123")
        )
    }

    // Test 4: Reject empty passwords.
    @Test
    fun insertUser_emptyPassword_fails() {

        assertFalse(
            db.insertUser("TestUser", "")
        )
    }

    // Test 5: Authenticate valid credentials.
    @Test
    fun authenticateUser_validCredentials_succeeds() {

        assertTrue(
            db.insertUser("TestUser", "Password123")
        )

        val userId = db.authenticateUser(
            "TestUser",
            "Password123"
        )

        assertTrue(userId > 0)
    }

    // Test 6: Reject incorrect passwords.
    @Test
    fun authenticateUser_incorrectPassword_fails() {

        db.insertUser("TestUser", "Password123")

        assertEquals(
            -1,
            db.authenticateUser(
                "TestUser",
                "WrongPassword"
            )
        )
    }

    // Test 7: Reject nonexistent users.
    @Test
    fun authenticateUser_unknownUser_fails() {

        assertEquals(
            -1,
            db.authenticateUser(
                "UnknownUser",
                "Password123"
            )
        )
    }

    // Test 8: Insert a valid inventory item.
    @Test
    fun insertItem_validItem_succeeds() {

        val userId = createUser("TestUser")

        assertTrue(
            db.insertItem(userId, "Hammer", 10)
        )
    }

    // Test 9: Retrieve stored inventory.
    @Test
    fun getAllItems_returnsStoredInventory() {

        val userId = createUser("TestUser")

        db.insertItem(userId, "Hammer", 10)
        db.insertItem(userId, "Screwdriver", 5)

        val items = db.getAllItems(userId)

        assertEquals(2, items.size)
    }

    // Test 10: Update an existing quantity.
    @Test
    fun updateItem_validQuantity_succeeds() {

        val userId = createUser("TestUser")

        db.insertItem(userId, "Hammer", 10)

        val item = db.getAllItems(userId).first()

        assertEquals(
            1,
            db.updateItem(userId, item.id, 25)
        )

        val updatedItem =
            db.findItemByName(userId, "Hammer")

        assertEquals(25, updatedItem?.quantity)
    }

    // Test 11: Delete an existing item.
    @Test
    fun deleteItem_existingItem_succeeds() {

        val userId = createUser("TestUser")

        db.insertItem(userId, "Hammer", 10)

        val item = db.getAllItems(userId).first()

        assertEquals(
            1,
            db.deleteItem(userId, item.id)
        )

        assertTrue(
            db.getAllItems(userId).isEmpty()
        )
    }

    // Test 12: Verify case-insensitive indexed lookup.
    @Test
    fun findItemByName_ignoresAsciiCase() {

        val userId = createUser("TestUser")

        db.insertItem(userId, "Hammer", 10)

        val item =
            db.findItemByName(userId, "HAMMER")

        assertNotNull(item)
        assertEquals("Hammer", item?.itemName)
        assertEquals(10, item?.quantity)
    }

    // Test 13: Reject negative quantities.
    @Test
    fun insertItem_negativeQuantity_fails() {

        val userId = createUser("TestUser")

        assertFalse(
            db.insertItem(userId, "Hammer", -1)
        )
    }

    // Test 14: Reject duplicate inventory names.
    @Test
    fun insertItem_duplicateName_fails() {

        val userId = createUser("TestUser")

        assertTrue(
            db.insertItem(userId, "Hammer", 10)
        )

        assertFalse(
            db.insertItem(userId, "HAMMER", 20)
        )
    }

    // Test 15: Enforce foreign key constraints.
    @Test
    fun insertItem_nonexistentUser_fails() {

        assertFalse(
            db.insertItem(99999, "Hammer", 10)
        )
    }

    // Test 16: Verify separate user inventories.
    @Test
    fun getAllItems_isolatesUserInventory() {

        val user1 = createUser("TestUser1")
        val user2 = createUser("TestUser2")

        assertTrue(
            db.insertItem(user1, "Hammer", 10)
        )

        assertTrue(
            db.insertItem(user2, "Hammer", 25)
        )

        val items1 = db.getAllItems(user1)
        val items2 = db.getAllItems(user2)

        assertEquals(1, items1.size)
        assertEquals(1, items2.size)

        assertEquals(10, items1.first().quantity)
        assertEquals(25, items2.first().quantity)
    }

    // Test 17: Prevent unauthorized item updates.
    @Test
    fun updateItem_differentUser_fails() {

        val user1 = createUser("TestUser1")
        val user2 = createUser("TestUser2")

        db.insertItem(user1, "Hammer", 10)

        val item = db.getAllItems(user1).first()

        assertEquals(
            0,
            db.updateItem(user2, item.id, 100)
        )

        assertEquals(
            10,
            db.findItemByName(user1, "Hammer")?.quantity
        )
    }

    // Test 18: Prevent unauthorized item deletion.
    @Test
    fun deleteItem_differentUser_fails() {

        val user1 = createUser("TestUser1")
        val user2 = createUser("TestUser2")

        db.insertItem(user1, "Hammer", 10)

        val item = db.getAllItems(user1).first()

        assertEquals(
            0,
            db.deleteItem(user2, item.id)
        )

        assertEquals(
            1,
            db.getAllItems(user1).size
        )
    }
}
