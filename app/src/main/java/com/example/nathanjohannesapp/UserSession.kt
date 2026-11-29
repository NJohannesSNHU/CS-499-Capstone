package com.example.nathanjohannesapp

/**
 * Maintains the authenticated user's identity
 * during the current application session.
 */
object UserSession {

    private var currentUserId: Int = -1

    @JvmStatic
    fun login(userId: Int) {

        require(userId > 0)

        currentUserId = userId
    }

    @JvmStatic
    fun getUserId(): Int {
        return currentUserId
    }

    @JvmStatic
    fun isLoggedIn(): Boolean {
        return currentUserId > 0
    }

    @JvmStatic
    fun logout() {
        currentUserId = -1
    }
}
