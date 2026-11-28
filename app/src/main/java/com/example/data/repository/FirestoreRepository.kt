package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.config.Constants
import com.example.core.firebase.OperationType
import com.example.core.firebase.PendingAuthProfile
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.AppAnnouncement
import com.example.core.model.AppLanguage
import com.example.core.model.AppThemeMode
import com.example.core.model.ChatMessage
import com.example.core.model.ChatMode
import com.example.core.model.ChatSession
import com.example.core.model.NotificationCategory
import com.example.core.model.ServiceIntegration
import com.example.core.model.StudioCreation
import com.example.core.model.SubscriptionPlan
import com.example.core.model.UserNotification
import com.example.core.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun currentUtcDateString(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    data class UserSyncOutcome(
        val profile: UserProfile,
        val isNewUser: Boolean,
        val dailyResetOccurred: Boolean,
        val currentUtcDate: String
    )

    suspend fun ensureUserProfile(firebaseUser: FirebaseUser): Result<UserProfile> =
        ensureUserProfileWithOutcome(firebaseUser).map { it.profile }

    suspend fun ensureUserProfileWithOutcome(firebaseUser: FirebaseUser): Result<UserSyncOutcome> {
        val uid = firebaseUser.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val today = currentUtcDateString()
            var isNewUser = false
            var dailyResetOccurred = false

            if (!snap.exists()) {
                isNewUser = true
                val email = firebaseUser.email.orEmpty()
                val displayName = firebaseUser.displayName?.takeIf { it.isNotBlank() }
                    ?: PendingAuthProfile.consumePendingDisplayName(email)
                    ?: email.substringBefore("@").ifBlank { "Sudan AI User" }
                val isBootstrapAdmin = firebaseUser.isEmailVerified &&
                    email.equals("mr7853026@gmail.com", ignoreCase = true)

                val payload = mapOf(
                    "userId" to uid,
                    "email" to email,
                    "displayName" to displayName.take(120),
                    "photoUrl" to firebaseUser.photoUrl?.toString()?.take(1000),
                    "plan" to SubscriptionPlan.FREE.key,
                    "role" to if (isBootstrapAdmin) "admin" else "user",
                    "accountStatus" to "active",
                    "dailyChatCount" to 0L,
                    "dailyImageCount" to 0L,
                    "dailyChatLimit" to SubscriptionPlan.FREE.dailyChatLimit,
                    "dailyImageLimit" to SubscriptionPlan.FREE.dailyImageLimit,
                    "bonusChatMessages" to 0L,
                    "totalRequests" to 0L,
                    "lastUsageDate" to today,
                    "language" to AppLanguage.AR.code,
                    "themeMode" to AppThemeMode.DARK.value,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                docRef.set(payload).await()
                if (isBootstrapAdmin) {
                    seedDefaultIntegrationsIfMissing(uid)
                }
            } else {
                val profile = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (profile != null && profile.lastUsageDate != today && profile.accountStatus == "active") {
                    dailyResetOccurred = true
                    val rolloverUpdates = mutableMapOf<String, Any>(
                        "dailyChatCount" to 0L,
                        "dailyImageCount" to 0L,
                        "bonusChatMessages" to 0L,
                        "lastUsageDate" to today,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (profile.plan == "free" && profile.dailyChatLimit != SubscriptionPlan.FREE.dailyChatLimit) {
                        rolloverUpdates["dailyChatLimit"] = SubscriptionPlan.FREE.dailyChatLimit
                    }
                    docRef.update(rolloverUpdates).await()
                } else if (profile != null && profile.plan == "free" &&
                    profile.dailyChatLimit > SubscriptionPlan.FREE.dailyChatLimit &&
                    profile.accountStatus == "active"
                ) {
                    docRef.update(
                        mapOf(
                            "dailyChatLimit" to SubscriptionPlan.FREE.dailyChatLimit,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                if (profile?.isAdminUser() == true) {
                    seedDefaultIntegrationsIfMissing(uid)
                }
            }

            val updatedSnap = docRef.get().await()
            val finalProfile = updatedSnap.toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: UserProfile(userId = uid)
            Result.success(
                UserSyncOutcome(
                    profile = finalProfile,
                    isNewUser = isNewUser,
                    dailyResetOccurred = dailyResetOccurred,
                    currentUtcDate = today
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> {
        val path = "users/$userId"
        return db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                }
                throw error
            }
    }

    suspend fun updatePreferences(
        userId: String,
        language: AppLanguage? = null,
        themeMode: AppThemeMode? = null
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user preference update." }
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (language != null) updates["language"] = language.code
            if (themeMode != null) updates["themeMode"] = themeMode.value
            db.collection("users").document(userId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordUsageIncrement(
        userId: String,
        isImageRequest: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user usage increment." }
            val today = currentUtcDateString()
            val docRef = db.collection("users").document(userId)
            val snap = docRef.get().await()
            val current = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val resetDaily = current != null && current.lastUsageDate != today

            val updates = mutableMapOf<String, Any>(
                "lastUsageDate" to today,
                "totalRequests" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (resetDaily) {
                updates["dailyChatCount"] = if (isImageRequest) 0L else 1L
                updates["dailyImageCount"] = if (isImageRequest) 1L else 0L
                updates["bonusChatMessages"] = 0L
                if (current?.plan == "free") {
                    updates["dailyChatLimit"] = SubscriptionPlan.FREE.dailyChatLimit
                }
            } else {
                if (isImageRequest) {
                    updates["dailyImageCount"] = FieldValue.increment(1L)
                } else {
                    updates["dailyChatCount"] = FieldValue.increment(1L)
                }
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun redeemVipActivationCode(userId: String, rawCode: String): Result<String> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user VIP activation." }
            val normalizedCode = rawCode.trim().uppercase(Locale.US)
            if (!Constants.VIP_ACTIVATION_CODES.contains(normalizedCode)) {
                return Result.failure(IllegalArgumentException("INVALID_VIP_CODE"))
            }
            db.collection("users").document(userId).update(
                mapOf(
                    "plan" to SubscriptionPlan.PRO.key,
                    "vipActivationCode" to normalizedCode,
                    "dailyChatLimit" to SubscriptionPlan.PRO.dailyChatLimit,
                    "dailyImageLimit" to SubscriptionPlan.PRO.dailyImageLimit,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(normalizedCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun grantRewardedBonusMessages(userId: String): Result<Long> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user bonus reward." }
            val docRef = db.collection("users").document(userId)
            val snap = docRef.get().await()
            val current = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val today = currentUtcDateString()
            val resetDaily = current != null && current.lastUsageDate != today
            val currentBonus = if (resetDaily) 0L else (current?.bonusChatMessages ?: 0L)
            val nextBonus = (currentBonus + Constants.REWARDED_AD_BONUS_MESSAGES).coerceAtMost(50L)

            val updates = mutableMapOf<String, Any>(
                "bonusChatMessages" to nextBonus,
                "lastUsageDate" to today,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (resetDaily) {
                updates["dailyChatCount"] = 0L
                updates["dailyImageCount"] = 0L
                if (current?.plan == "free") {
                    updates["dailyChatLimit"] = SubscriptionPlan.FREE.dailyChatLimit
                }
            }
            docRef.update(updates).await()
            Result.success(nextBonus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Chat Sessions & Messages ---

    fun observeSessions(userId: String): Flow<List<ChatSession>> {
        val path = "users/$userId/sessions"
        return db.collection("users").document(userId).collection("sessions")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ChatSession::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    fun observeMessages(userId: String, sessionId: String): Flow<List<ChatMessage>> {
        val path = "users/$userId/sessions/$sessionId/messages"
        return db.collection("users").document(userId)
            .collection("sessions").document(sessionId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ChatMessage::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun createSession(
        userId: String,
        title: String,
        mode: ChatMode
    ): Result<String> {
        val path = "users/$userId/sessions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user session creation." }
            val safeTitle = title.trim().ifBlank { "Sudan AI Chat" }.take(150)
            val docRef = db.collection("users").document(userId).collection("sessions").document()
            val payload = mapOf(
                "userId" to userId,
                "title" to safeTitle,
                "mode" to mode.key,
                "lastMessagePreview" to "",
                "messageCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addChatMessage(
        userId: String,
        sessionId: String,
        sender: String,
        text: String,
        hasImage: Boolean = false,
        attachmentName: String? = null,
        modelUsed: String? = null,
        newSessionTitleIfFirst: String? = null,
        mode: ChatMode? = null
    ): Result<Unit> {
        val msgPath = "users/$userId/sessions/$sessionId/messages"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user message write." }
            val safeText = text.take(100_000).ifBlank { " " }

            val sessionRef = db.collection("users").document(userId)
                .collection("sessions").document(sessionId)
            val msgRef = sessionRef.collection("messages").document()

            val msgPayload = mapOf(
                "userId" to userId,
                "sessionId" to sessionId,
                "sender" to sender,
                "text" to safeText,
                "hasImage" to hasImage,
                "attachmentName" to attachmentName?.take(255),
                "modelUsed" to modelUsed?.take(100),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            msgRef.set(msgPayload).await()

            val sessionUpdates = mutableMapOf<String, Any>(
                "lastMessagePreview" to safeText.replace("\n", " ").take(500),
                "messageCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!newSessionTitleIfFirst.isNullOrBlank()) {
                sessionUpdates["title"] = newSessionTitleIfFirst.trim().take(150)
            }
            if (mode != null) {
                sessionUpdates["mode"] = mode.key
            }
            sessionRef.update(sessionUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSession(userId: String, sessionId: String): Result<Unit> {
        val path = "users/$userId/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user session delete." }
            db.collection("users").document(userId)
                .collection("sessions").document(sessionId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Studio Creations (Image, Video, Music, Code) ---

    fun observeCreations(userId: String): Flow<List<StudioCreation>> {
        val path = "users/$userId/creations"
        return db.collection("users").document(userId).collection("creations")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    StudioCreation::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun saveStudioCreation(
        userId: String,
        studioType: String,
        title: String,
        prompt: String,
        outputText: String,
        style: String,
        status: String
    ): Result<Unit> {
        val path = "users/$userId/creations"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user creation write." }
            val docRef = db.collection("users").document(userId).collection("creations").document()
            val payload = mapOf(
                "userId" to userId,
                "studioType" to studioType,
                "title" to title.trim().ifBlank { "Creation" }.take(150),
                "prompt" to prompt.trim().ifBlank { "-" }.take(5000),
                "outputText" to outputText.take(100_000),
                "style" to style.take(100),
                "status" to status,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- User Notifications & Global Announcements ---

    fun observeNotifications(userId: String): Flow<List<UserNotification>> {
        val path = "users/$userId/notifications"
        return db.collection("users").document(userId).collection("notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(60)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    UserNotification::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun createUserNotification(
        userId: String,
        category: NotificationCategory,
        title: String,
        body: String,
        promoNote: String = "",
        isVipAdFree: Boolean = false,
        targetTab: Int = category.defaultTargetTab,
        documentId: String? = null
    ): Result<Unit> {
        val path = "users/$userId/notifications"
        return try {
            requireUserId()
            val col = db.collection("users").document(userId).collection("notifications")
            val docRef = if (!documentId.isNullOrBlank()) col.document(documentId) else col.document()
            if (!documentId.isNullOrBlank() && docRef.get().await().exists()) {
                return Result.success(Unit)
            }
            // Enforce VIP ad-free invariant before writing
            val safePromo = if (isVipAdFree) "" else promoNote.trim().take(300)
            val payload = mapOf(
                "userId" to userId,
                "category" to category.key,
                "title" to title.trim().ifBlank { "Sudan AI" }.take(150),
                "body" to body.trim().ifBlank { " " }.take(2000),
                "promoNote" to safePromo,
                "isVipAdFree" to isVipAdFree,
                "isRead" to false,
                "targetTab" to targetTab.coerceIn(-1, 10),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(userId: String, notificationId: String): Result<Unit> {
        val path = "users/$userId/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user notification update." }
            db.collection("users").document(userId)
                .collection("notifications").document(notificationId)
                .update("isRead", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(userId: String, unreadIds: List<String>): Result<Unit> {
        val path = "users/$userId/notifications"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user notification update." }
            if (unreadIds.isEmpty()) return Result.success(Unit)
            val col = db.collection("users").document(userId).collection("notifications")
            val batch = db.batch()
            unreadIds.take(50).forEach { id ->
                batch.update(col.document(id), "isRead", true)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(userId: String, notificationId: String): Result<Unit> {
        val path = "users/$userId/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user notification delete." }
            db.collection("users").document(userId)
                .collection("notifications").document(notificationId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeAnnouncements(): Flow<List<AppAnnouncement>> {
        val path = "announcements"
        return db.collection("announcements")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(20)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    AppAnnouncement::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                throw error
            }
    }

    suspend fun adminPublishAnnouncement(
        category: NotificationCategory,
        titleEn: String,
        titleAr: String,
        bodyEn: String,
        bodyAr: String,
        versionTag: String,
        promoNote: String
    ): Result<Unit> {
        val path = "announcements"
        return try {
            val adminUid = requireUserId()
            val col = db.collection("announcements")
            val docRef = col.document()
            val safeCategory = if (category == NotificationCategory.APP_UPDATE) "app_update" else "ai_assistant"
            val payload = mapOf(
                "announcementId" to docRef.id,
                "category" to safeCategory,
                "titleEn" to titleEn.trim().ifBlank { "Sudan AI Update" }.take(150),
                "titleAr" to titleAr.trim().ifBlank { "تحديث Sudan AI" }.take(150),
                "bodyEn" to bodyEn.trim().ifBlank { " " }.take(2000),
                "bodyAr" to bodyAr.trim().ifBlank { " " }.take(2000),
                "versionTag" to versionTag.trim().take(50),
                "promoNote" to promoNote.trim().take(300),
                "createdBy" to adminUid,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Service Integrations & Admin Operations ---

    fun observeServiceIntegrations(): Flow<List<ServiceIntegration>> {
        val path = "service_integrations"
        return db.collection("service_integrations")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ServiceIntegration::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                throw error
            }
    }

    fun observeAllUsersAdmin(): Flow<List<UserProfile>> {
        val path = "users"
        return db.collection("users")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                throw error
            }
    }

    suspend fun adminUpdateUserPlanAndStatus(
        targetUserId: String,
        plan: SubscriptionPlan,
        accountStatus: String
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "plan" to plan.key,
                    "dailyChatLimit" to plan.dailyChatLimit,
                    "dailyImageLimit" to plan.dailyImageLimit,
                    "accountStatus" to accountStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateServiceIntegration(
        serviceKey: String,
        connected: Boolean,
        enabled: Boolean,
        endpointNote: String
    ): Result<Unit> {
        val path = "service_integrations/$serviceKey"
        return try {
            val adminUid = requireUserId()
            db.collection("service_integrations").document(serviceKey).update(
                mapOf(
                    "connected" to connected,
                    "enabled" to enabled,
                    "endpointNote" to endpointNote.take(300),
                    "updatedBy" to adminUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun seedDefaultIntegrationsIfMissing(adminUid: String) {
        val defaults = listOf(
            mapOf(
                "serviceKey" to "gemini_chat",
                "displayNameEn" to "Gemini Chat & Reasoning",
                "displayNameAr" to "محادثة وبرمجة Gemini",
                "provider" to "Firebase AI Logic (Gemini 3.8 / 4 Argon)",
                "connected" to true,
                "enabled" to true,
                "endpointNote" to "Active via Firebase AI Logic & App Check",
                "updatedBy" to adminUid,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            mapOf(
                "serviceKey" to "gemini_image",
                "displayNameEn" to "AI Image Generator",
                "displayNameAr" to "مولد وتعديل الصور",
                "provider" to "Firebase AI Logic (Nano Banana 2.1)",
                "connected" to true,
                "enabled" to true,
                "endpointNote" to "Active via Firebase AI Logic Image Generation",
                "updatedBy" to adminUid,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            mapOf(
                "serviceKey" to "video_api",
                "displayNameEn" to "AI Video Rendering",
                "displayNameAr" to "استوديو توليد الفيديو",
                "provider" to "Hugging Face Inference API (Wan-AI/Wan2.1-T2V-1.3B)",
                "connected" to true,
                "enabled" to true,
                "endpointNote" to "Active via Hugging Face Inference API (https://huggingface.co) using Wan-AI/Wan2.1-T2V-1.3B.",
                "updatedBy" to adminUid,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            mapOf(
                "serviceKey" to "music_api",
                "displayNameEn" to "AI Music Audio Synthesis",
                "displayNameAr" to "استوديو توليد الصوت الموسيقي",
                "provider" to "External Music API (Suno / Udio)",
                "connected" to false,
                "enabled" to false,
                "endpointNote" to "Lyrics & music prompts active via Gemini; audio MP3 awaits external API backend.",
                "updatedBy" to adminUid,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            mapOf(
                "serviceKey" to "voice_engine",
                "displayNameEn" to "Arabic & Global Voice Assistant",
                "displayNameAr" to "المساعد الصوتي العربي والعالمي",
                "provider" to "Android SpeechRecognizer + TTS + Gemini",
                "connected" to true,
                "enabled" to true,
                "endpointNote" to "On-device Speech-to-Text & Text-to-Speech paired with Gemini",
                "updatedBy" to adminUid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        val col = db.collection("service_integrations")
        for (item in defaults) {
            val key = item["serviceKey"] as String
            val docRef = col.document(key)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(item).await()
            }
        }
    }
}
