package com.example.inventoryapp.data.repository

import com.example.inventoryapp.data.local.dao.UserDao
import com.example.inventoryapp.data.local.entity.UserEntity
import com.example.inventoryapp.data.local.entity.UserRole
import com.example.inventoryapp.data.prefs.AppSessionStore
import com.example.inventoryapp.util.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class AuthRepository(
    private val userDao: UserDao,
    private val sessionStore: AppSessionStore
) {
    val currentUser: Flow<UserEntity?> = sessionStore.loggedInUserId.flatMapLatest { userId ->
        if (userId.isNullOrBlank()) {
            flowOf(null)
        } else {
            userDao.observeById(userId)
        }
    }

    suspend fun getCurrentUser(): UserEntity? = withContext(Dispatchers.IO) {
        val currentId = sessionStore.loggedInUserId.firstOrNull() ?: return@withContext null
        userDao.findById(currentId)
    }

    suspend fun signUp(
        fullName: String,
        email: String,
        password: String,
        role: UserRole = UserRole.OWNER,
        phoneNumber: String = ""
    ): Result<UserEntity> = withContext(Dispatchers.IO) {
        try {
            val cleanName = fullName.trim()
            val cleanEmail = email.trim().lowercase()
            val cleanPhone = phoneNumber.trim()

            if (cleanName.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Please enter your full name"))
            }
            if (!isValidEmail(cleanEmail)) {
                return@withContext Result.failure(IllegalArgumentException("Please enter a valid email address"))
            }
            if (password.length < 6) {
                return@withContext Result.failure(IllegalArgumentException("Password must be at least 6 characters"))
            }

            val existing = userDao.findByEmail(cleanEmail)
            if (existing != null) {
                return@withContext Result.failure(IllegalArgumentException("An account with this email already exists"))
            }

            val prefix = if (role == UserRole.SUPPLIER) "SUP" else "MID"
            val randomSuffix = (1000..9999).random().toString()
            val generatedCode = "$prefix-$randomSuffix"

            val passwordHash = PasswordHasher.hash(password)
            val newUser = UserEntity(
                fullName = cleanName,
                email = cleanEmail,
                passwordHash = passwordHash,
                role = role,
                phoneNumber = cleanPhone,
                uniqueCode = generatedCode
            )
            userDao.insert(newUser)
            sessionStore.setLoggedInUserId(newUser.id)
            Result.success(newUser)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun login(
        email: String,
        password: String
    ): Result<UserEntity> = withContext(Dispatchers.IO) {
        try {
            val cleanEmail = email.trim().lowercase()
            if (!isValidEmail(cleanEmail)) {
                return@withContext Result.failure(IllegalArgumentException("Please enter a valid email address"))
            }
            if (password.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Please enter your password"))
            }

            val user = userDao.findByEmail(cleanEmail)
                ?: return@withContext Result.failure(IllegalArgumentException("No account found with this email"))

            val passwordMatches = PasswordHasher.verify(password, user.passwordHash)
            if (!passwordMatches) {
                return@withContext Result.failure(IllegalArgumentException("Incorrect password"))
            }

            sessionStore.setLoggedInUserId(user.id)
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resetPassword(
        email: String,
        newPassword: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanEmail = email.trim().lowercase()
            if (!isValidEmail(cleanEmail)) {
                return@withContext Result.failure(IllegalArgumentException("Please enter a valid email address"))
            }
            if (newPassword.length < 6) {
                return@withContext Result.failure(IllegalArgumentException("New password must be at least 6 characters"))
            }

            val user = userDao.findByEmail(cleanEmail)
                ?: return@withContext Result.failure(IllegalArgumentException("No account found with this email"))

            val newHash = PasswordHasher.hash(newPassword)
            userDao.updatePassword(user.id, newHash)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun demoLogin(role: UserRole): Result<UserEntity> = withContext(Dispatchers.IO) {
        try {
            val email = if (role == UserRole.SUPPLIER) "supplier@inventory.com" else "middleman@inventory.com"
            val name = if (role == UserRole.SUPPLIER) "Pacific Seafood (Supplier)" else "Anthony (Middle Man)"
            val code = if (role == UserRole.SUPPLIER) "SUP-1001" else "MID-1001"
            val existing = userDao.findByEmail(email)
            val user = if (existing != null) {
                existing
            } else {
                val newUser = UserEntity(
                    fullName = name,
                    email = email,
                    passwordHash = PasswordHasher.hash("123456"),
                    role = role,
                    phoneNumber = "+1 (555) 019-2831",
                    uniqueCode = code
                )
                userDao.insert(newUser)
                newUser
            }
            sessionStore.setLoggedInUserId(user.id)
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }


    suspend fun logout() = withContext(Dispatchers.IO) {
        sessionStore.clearSession()
    }

    suspend fun updateProfile(
        userId: String,
        fullName: String,
        phoneNumber: String,
        uniqueCode: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val existing = userDao.findById(userId)
            if (existing != null) {
                userDao.updateProfile(userId, fullName, phoneNumber, uniqueCode)
            } else {
                userDao.insert(
                    UserEntity(
                        id = userId,
                        fullName = fullName,
                        email = "",
                        passwordHash = "",
                        role = UserRole.OWNER,
                        uniqueCode = uniqueCode,
                        phoneNumber = phoneNumber
                    )
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    private fun isValidEmail(email: String): Boolean {
        return email.isNotBlank() && emailRegex.matches(email)
    }
}
