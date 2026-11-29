
package com.example.nathanjohannesapp

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * CS 499 - Enhancement Three: Databases
 *
 * Provides secure password hashing and verification.
 * Passwords are hashed using PBKDF2 with a unique
 * randomly generated salt for each user.
 */
object PasswordHasher {

    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 600000
    private const val KEY_LENGTH = 256
    private const val SALT_LENGTH = 16

    private val secureRandom = SecureRandom()

    /**
     * Generates a cryptographically secure random salt.
     */
    fun generateSalt(): ByteArray {

        val salt = ByteArray(SALT_LENGTH)

        secureRandom.nextBytes(salt)

        return salt
    }

    /**
     * Generates a password hash using PBKDF2.
     */
    fun hashPassword(
        password: String,
        salt: ByteArray
    ): ByteArray {

        val passwordChars = password.toCharArray()

        val specification = PBEKeySpec(
            passwordChars,
            salt,
            ITERATIONS,
            KEY_LENGTH
        )

        return try {

            val factory =
                SecretKeyFactory.getInstance(ALGORITHM)

            factory.generateSecret(specification).encoded

        } finally {

            specification.clearPassword()
            passwordChars.fill('\u0000')
        }
    }

    /**
     * Verifies a password against a previously stored hash.
     */
    fun verifyPassword(
        password: String,
        salt: ByteArray,
        storedHash: ByteArray
    ): Boolean {

        val calculatedHash = hashPassword(
            password,
            salt
        )

        return try {

            MessageDigest.isEqual(
                calculatedHash,
                storedHash
            )

        } finally {

            calculatedHash.fill(0)
        }
    }
}
