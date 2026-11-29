
package com.example.nathanjohannesapp

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.concurrent.Executors
import android.util.Log

class MainActivity : AppCompatActivity() {

    private lateinit var usernameEditText: EditText
    private lateinit var passwordEditText: EditText
    private lateinit var loginButton: Button
    private lateinit var createButton: Button
    private lateinit var dbHelper: DatabaseHelper

    // Execute database and password operations off the UI thread.
    private val executor =
        Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        UserSession.logout()

        dbHelper = DatabaseHelper(applicationContext)

        usernameEditText =
            findViewById(R.id.etUsername)

        passwordEditText =
            findViewById(R.id.etPassword)

        loginButton =
            findViewById(R.id.btnLogin)

        createButton =
            findViewById(R.id.btnCreateAccount)

        loginButton.setOnClickListener {
            loginUser()
        }

        createButton.setOnClickListener {
            createAccount()
        }
    }

    // Authenticate the user on a background thread.
    private fun loginUser() {

        val username =
            usernameEditText.text.toString()

        val password =
            passwordEditText.text.toString()

        if (username.isBlank() || password.isBlank()) {

            showMessage("Enter a username and password.")
            return
        }

        setButtonsEnabled(false)

        executor.execute {

            try {

                val userId = dbHelper.authenticateUser(
                    username,
                    password
                )

                runOnUiThread {

                    if (isDestroyed || isFinishing) {
                        return@runOnUiThread
                    }

                    setButtonsEnabled(true)

                    if (userId > 0) {

                        UserSession.login(userId)

                        passwordEditText.text.clear()

                        startActivity(
                            Intent(
                                this,
                                Inventory::class.java
                            )
                        )

                        finish()

                    } else {

                        showMessage("Invalid Login")
                    }
                }

            } catch (e: Exception) {

                Log.e("InventoryAuth", "Login failed", e)

                runOnUiThread {

                    if (!isDestroyed && !isFinishing) {

                        setButtonsEnabled(true)

                        showMessage(
                            "Unable to access the database."
                        )
                    }
                }
            }
        }
    }

    // Register a user with a salted password hash.
    private fun createAccount() {

        val username =
            usernameEditText.text.toString().trim()

        val password =
            passwordEditText.text.toString()

        if (username.isBlank() || password.isBlank()) {

            showMessage("Enter a username and password.")
            return
        }

        setButtonsEnabled(false)

        executor.execute {

            try {

                val success = dbHelper.insertUser(
                    username,
                    password
                )

                runOnUiThread {

                    if (isDestroyed || isFinishing) {
                        return@runOnUiThread
                    }

                    setButtonsEnabled(true)

                    if (success) {

                        showMessage("Account Created")

                    } else {

                        showMessage(
                            "Unable to create account. " +
                                    "Username may already exist."
                        )
                    }
                }

            } catch (e: Exception) {

                Log.e("InventoryAuth", "Account creation failed", e)

                runOnUiThread {

                    if (!isDestroyed && !isFinishing) {

                        setButtonsEnabled(true)

                        showMessage(
                            "Unable to access the database."
                        )
                    }
                }
            }
        }
    }

    // Prevent overlapping authentication requests.
    private fun setButtonsEnabled(enabled: Boolean) {

        loginButton.isEnabled = enabled
        createButton.isEnabled = enabled
    }

    private fun showMessage(message: String) {

        Toast.makeText(
            this,
            message,
            Toast.LENGTH_SHORT
        ).show()
    }

    override fun onDestroy() {

        // Close the database after pending work finishes.
        executor.execute {
            dbHelper.close()
        }

        executor.shutdown()

        super.onDestroy()
    }
}
