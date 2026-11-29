
package com.example.nathanjohannesapp

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/**
 * CS 499 - Enhancement Three
 *
 * Automated tests for secure password hashing,
 * salt generation, and password verification.
 */
@RunWith(AndroidJUnit4::class)
class PasswordHasherTest {

    // Test 1: Verify the generated salt length.
    @Test
    fun generateSalt_returnsCorrectLength() {

        val salt = PasswordHasher.generateSalt()

        assertEquals(16, salt.size)
    }

    // Test 2: Verify salts are randomly generated.
    @Test
    fun generateSalt_producesDifferentValues() {

        val salt1 = PasswordHasher.generateSalt()
        val salt2 = PasswordHasher.generateSalt()

        assertFalse(salt1.contentEquals(salt2))
    }

    // Test 3: Verify the generated hash length.
    @Test
    fun hashPassword_returnsCorrectLength() {

        val salt = PasswordHasher.generateSalt()

        val hash = PasswordHasher.hashPassword(
            "TestPassword123",
            salt
        )

        assertEquals(32, hash.size)
    }

    // Test 4: Verify hashing is consistent when
    // the password and salt are identical.
    @Test
    fun hashPassword_samePasswordAndSalt_sameHash() {

        val salt = PasswordHasher.generateSalt()

        val hash1 = PasswordHasher.hashPassword(
            "TestPassword123",
            salt
        )

        val hash2 = PasswordHasher.hashPassword(
            "TestPassword123",
            salt
        )

        assertArrayEquals(hash1, hash2)
    }

    // Test 5: Verify different salts produce
    // different hashes for the same password.
    @Test
    fun hashPassword_differentSalts_differentHashes() {

        val salt1 = PasswordHasher.generateSalt()
        val salt2 = PasswordHasher.generateSalt()

        val hash1 = PasswordHasher.hashPassword(
            "TestPassword123",
            salt1
        )

        val hash2 = PasswordHasher.hashPassword(
            "TestPassword123",
            salt2
        )

        assertFalse(hash1.contentEquals(hash2))
    }

    // Test 6: Verify correct passwords are accepted
    // and incorrect passwords are rejected.
    @Test
    fun verifyPassword_validatesCredentials() {

        val salt = PasswordHasher.generateSalt()

        val hash = PasswordHasher.hashPassword(
            "TestPassword123",
            salt
        )

        assertTrue(
            PasswordHasher.verifyPassword(
                "TestPassword123",
                salt,
                hash
            )
        )

        assertFalse(
            PasswordHasher.verifyPassword(
                "IncorrectPassword",
                salt,
                hash
            )
        )
    }
}
