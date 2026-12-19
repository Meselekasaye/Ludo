package com.example.data

import com.example.models.ChatMessage
import com.example.models.HabeshaCatalog
import com.example.models.MatchThread
import com.example.models.PremiumPlan
import com.example.models.PremiumRequest
import com.example.models.Swipe
import com.example.models.SwipeAction
import com.example.models.UserAccount
import com.example.models.UserProfile
import com.google.firebase.Firebase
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
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar

class HabeshaRepository(private val db: FirebaseFirestore) {

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun currentEmail(): String = auth.currentUser?.email ?: ""

    private fun currentDisplayName(): String = auth.currentUser?.displayName ?: "Member"

    fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(HabeshaCatalog.ADMIN_EMAIL, ignoreCase = true)
    }

    suspend fun checkIsAdminDoc(uid: String): Boolean {
        if (isCurrentUserAdmin()) return true
        return try {
            val snap = db.collection("admins").document(uid).get().await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    // --- Account & Profile ---

    fun observeMyProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "profiles/$uid"
        emitAll(
            db.collection("profiles").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureAccountDocument(uid: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Signed-in user mismatch" }
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "email" to currentEmail().take(120),
                    "displayName" to currentDisplayName().take(80),
                    "premium" to false,
                    "premiumPlan" to "",
                    "premiumEndMs" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createProfile(
        uid: String,
        name: String,
        age: Int,
        gender: String,
        lookingFor: String,
        city: String,
        bio: String,
        photos: List<String>,
        interests: List<String>,
        language: String
    ): Result<Unit> {
        val path = "profiles/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Signed-in user mismatch" }
            val cleanName = name.trim().take(60)
            require(cleanName.length >= 2) { "Name must be at least 2 characters" }
            val cleanAge = age.coerceIn(18, 99).toLong()
            val cleanCity = city.trim().take(60)
            require(cleanCity.isNotEmpty()) { "City is required" }
            val cleanBio = bio.trim().take(300)
            val cleanGender = if (gender in listOf("female", "male", "other")) gender else "female"
            val cleanLookingFor = if (lookingFor in listOf("everyone", "female", "male")) lookingFor else "everyone"
            val cleanLang = if (language == "am") "am" else "en"
            val cleanPhotos = photos.take(4)
            val cleanInterests = interests.take(8).map { it.take(32) }

            val profilePayload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "age" to cleanAge,
                "gender" to cleanGender,
                "lookingFor" to cleanLookingFor,
                "city" to cleanCity,
                "bio" to cleanBio,
                "photos" to cleanPhotos,
                "interests" to cleanInterests,
                "language" to cleanLang,
                "premium" to false,
                "premiumPlan" to "",
                "premiumStartMs" to 0L,
                "premiumEndMs" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val accountRef = db.collection("users").document(uid)
            val accountSnap = accountRef.get().await()
            val batch = db.batch()
            batch.set(db.collection("profiles").document(uid), profilePayload)
            if (!accountSnap.exists()) {
                batch.set(
                    accountRef,
                    mapOf(
                        "userId" to uid,
                        "email" to currentEmail().take(120),
                        "displayName" to cleanName,
                        "premium" to false,
                        "premiumPlan" to "",
                        "premiumEndMs" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    accountRef,
                    mapOf(
                        "displayName" to cleanName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        uid: String,
        name: String,
        age: Int,
        gender: String,
        lookingFor: String,
        city: String,
        bio: String,
        photos: List<String>,
        interests: List<String>,
        language: String
    ): Result<Unit> {
        val path = "profiles/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Signed-in user mismatch" }
            val cleanName = name.trim().take(60)
            require(cleanName.length >= 2) { "Name must be at least 2 characters" }
            val cleanCity = city.trim().take(60)
            require(cleanCity.isNotEmpty()) { "City is required" }

            val updates = mapOf(
                "name" to cleanName,
                "age" to age.coerceIn(18, 99).toLong(),
                "gender" to if (gender in listOf("female", "male", "other")) gender else "female",
                "lookingFor" to if (lookingFor in listOf("everyone", "female", "male")) lookingFor else "everyone",
                "city" to cleanCity,
                "bio" to bio.trim().take(300),
                "photos" to photos.take(4),
                "interests" to interests.take(8).map { it.take(32) },
                "language" to if (language == "am") "am" else "en",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.update(db.collection("profiles").document(uid), updates)
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "displayName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLanguage(uid: String, languageCode: String): Result<Unit> {
        val path = "profiles/$uid"
        return try {
            val activeUid = requireUserId()
            if (activeUid != uid) return Result.success(Unit)
            val code = if (languageCode == "am") "am" else "en"
            db.collection("profiles").document(uid).update(
                mapOf(
                    "language" to code,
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

    /**
     * Checks if the user's premium subscription has expired and automatically resets it
     * (mirrors the expiry check in the original MainActivity.kt).
     */
    suspend fun expirePremiumIfNeeded(profile: UserProfile): Result<Unit> {
        if (!profile.premium || profile.premiumEndMs <= 0L) return Result.success(Unit)
        if (System.currentTimeMillis() <= profile.premiumEndMs) return Result.success(Unit)
        val path = "profiles/${profile.userId}"
        return try {
            val activeUid = requireUserId()
            if (activeUid != profile.userId) return Result.success(Unit)
            val batch = db.batch()
            batch.update(
                db.collection("profiles").document(profile.userId),
                mapOf(
                    "premium" to false,
                    "premiumPlan" to "",
                    "premiumStartMs" to 0L,
                    "premiumEndMs" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(profile.userId),
                mapOf(
                    "premium" to false,
                    "premiumPlan" to "",
                    "premiumEndMs" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Discovery & Matching ---

    suspend fun getProfileById(uid: String): UserProfile? {
        if (uid.isBlank()) return null
        val path = "profiles/$uid"
        return try {
            val snap = db.collection("profiles").document(uid).get().await()
            if (snap.exists()) {
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            null
        }
    }

    fun observeDiscoveryProfiles(
        uid: String,
        city: String,
        gender: String,
        limit: Int
    ): Flow<PagedProfiles> = flow {
        val path = "profiles"
        var query: Query = db.collection("profiles")
        if (city.isNotBlank()) {
            query = query.whereEqualTo("city", city)
        }
        if (gender != "everyone") {
            query = query.whereEqualTo("gender", gender)
        }
        query = query
            .orderBy("premium", Query.Direction.DESCENDING)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(limit.toLong())

        emitAll(
            query.snapshots()
                .map { snapshot ->
                    val docs = snapshot.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    PagedProfiles(
                        profiles = docs.filter { it.userId != uid && it.userId.isNotBlank() },
                        rawCount = snapshot.size()
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMySwipes(uid: String, limit: Int = 500): Flow<List<Swipe>> = flow {
        val path = "swipes"
        emitAll(
            db.collection("swipes")
                .whereEqualTo("fromUid", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Swipe::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun recordSwipeAndCheckMatch(
        myProfile: UserProfile,
        targetProfile: UserProfile,
        action: SwipeAction
    ): Result<MatchThread?> {
        val myUid = myProfile.userId
        val targetUid = targetProfile.userId
        val swipeId = "${myUid}_${targetUid}"
        val path = "swipes/$swipeId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == myUid) { "Signed-in user mismatch" }

            val swipePayload = mapOf(
                "fromUid" to myUid,
                "toUid" to targetUid,
                "action" to action.code,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("swipes").document(swipeId).set(swipePayload).await()

            if (action == SwipeAction.PASS) {
                return Result.success(null)
            }

            // Check reciprocal swipe using single-doc GET (permitted when toUid == request.auth.uid)
            val reciprocalId = "${targetUid}_${myUid}"
            val reciprocalSnap = try {
                db.collection("swipes").document(reciprocalId).get().await()
            } catch (_: FirebaseFirestoreException) {
                null
            }

            val reciprocalAction = reciprocalSnap?.getString("action")
            if (reciprocalAction == SwipeAction.LIKE.code || reciprocalAction == SwipeAction.SUPER_LIKE.code) {
                val (uidA, nameA, photoA, uidB, nameB, photoB) = if (myUid < targetUid) {
                    MatchTuple(
                        myUid,
                        myProfile.name.take(60),
                        myProfile.photos.firstOrNull().orEmpty(),
                        targetUid,
                        targetProfile.name.take(60),
                        targetProfile.photos.firstOrNull().orEmpty()
                    )
                } else {
                    MatchTuple(
                        targetUid,
                        targetProfile.name.take(60),
                        targetProfile.photos.firstOrNull().orEmpty(),
                        myUid,
                        myProfile.name.take(60),
                        myProfile.photos.firstOrNull().orEmpty()
                    )
                }
                val matchId = "${uidA}_${uidB}"
                val matchRef = db.collection("matches").document(matchId)
                val existingMatch = try {
                    matchRef.get().await()
                } catch (_: FirebaseFirestoreException) {
                    null
                }
                if (existingMatch == null || !existingMatch.exists()) {
                    val matchPayload = mapOf(
                        "memberUids" to listOf(uidA, uidB),
                        "userAId" to uidA,
                        "userAName" to nameA,
                        "userAPhoto" to photoA,
                        "userBId" to uidB,
                        "userBName" to nameB,
                        "userBPhoto" to photoB,
                        "lastMessage" to "",
                        "lastSenderId" to myUid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    matchRef.set(matchPayload).await()
                }
                val matchObj = MatchThread(
                    id = matchId,
                    memberUids = listOf(uidA, uidB),
                    userAId = uidA,
                    userAName = nameA,
                    userAPhoto = photoA,
                    userBId = uidB,
                    userBName = nameB,
                    userBPhoto = photoB
                )
                Result.success(matchObj)
            } else {
                Result.success(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearPassedSwipes(uid: String, passedSwipes: List<Swipe>): Result<Unit> {
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val validSwipes = passedSwipes.filter { it.id.isNotBlank() }
            if (validSwipes.isEmpty()) return Result.success(Unit)
            // Chunk into batches of 400 to stay safely below Firestore's 500-write batch limit
            validSwipes.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { swipe ->
                    batch.delete(db.collection("swipes").document(swipe.id))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "swipes")
            Result.failure(e)
        }
    }

    // --- Matches & Real-Time Chat ---

    fun observeMatches(uid: String, limit: Int): Flow<List<MatchThread>> = flow {
        val path = "matches"
        emitAll(
            db.collection("matches")
                .whereArrayContains("memberUids", uid)
                .orderBy("lastMessageAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MatchThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMessages(matchId: String, uid: String, limit: Int): Flow<List<ChatMessage>> = flow {
        val path = "matches/$matchId/messages"
        emitAll(
            db.collection("matches").document(matchId)
                .collection("messages")
                .whereArrayContains("memberUids", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .asReversed()
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun sendMessage(
        match: MatchThread,
        senderUid: String,
        text: String
    ): Result<Unit> {
        val cleanText = text.trim().take(1000)
        if (cleanText.isEmpty()) return Result.success(Unit)
        val path = "matches/${match.id}/messages"
        return try {
            val activeUid = requireUserId()
            check(activeUid == senderUid)
            val msgRef = db.collection("matches").document(match.id)
                .collection("messages").document()
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "matchId" to match.id,
                    "senderId" to senderUid,
                    "memberUids" to match.memberUids,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("matches").document(match.id),
                mapOf(
                    "lastMessage" to cleanText.take(500),
                    "lastSenderId" to senderUid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Telebirr Premium Requests ---

    fun observeMyPremiumRequests(uid: String, limit: Int = 20): Flow<List<PremiumRequest>> = flow {
        val path = "premium_requests"
        emitAll(
            db.collection("premium_requests")
                .whereEqualTo("userId", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PremiumRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun submitPremiumRequest(
        uid: String,
        userName: String,
        plan: PremiumPlan,
        telebirrRef: String
    ): Result<Unit> {
        val cleanRef = telebirrRef.trim().take(40)
        if (cleanRef.length < 4) {
            return Result.failure(IllegalArgumentException("Reference must be at least 4 characters"))
        }
        val path = "premium_requests"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val docRef = db.collection("premium_requests").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "userName" to userName.trim().ifBlank { "Member" }.take(80),
                    "plan" to plan.code,
                    "amountEtb" to plan.amountEtb,
                    "telebirrRef" to cleanRef,
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Admin Premium Activation ---

    fun observeAllUsersForAdmin(limit: Int): Flow<List<UserAccount>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeAllRequestsForAdmin(pendingOnly: Boolean, limit: Int): Flow<List<PremiumRequest>> = flow {
        val uid = requireUserId()
        val path = "premium_requests"
        val baseQuery: Query = if (pendingOnly) {
            db.collection("premium_requests").whereEqualTo("status", "pending")
        } else {
            db.collection("premium_requests")
        }
        emitAll(
            baseQuery
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PremiumRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun adminActivatePremium(
        targetUserId: String,
        plan: PremiumPlan,
        requestId: String? = null
    ): Result<Unit> {
        val cleanUid = targetUserId.trim()
        if (cleanUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Target User UID is required"))
        }
        val path = "profiles/$cleanUid"
        return try {
            requireUserId()
            val startMs = System.currentTimeMillis()
            val cal = Calendar.getInstance().apply {
                timeInMillis = startMs
                add(Calendar.MONTH, plan.months)
            }
            val endMs = cal.timeInMillis

            val batch = db.batch()
            val profileRef = db.collection("profiles").document(cleanUid)
            val userRef = db.collection("users").document(cleanUid)
            val profileSnap = profileRef.get().await()
            val userSnap = userRef.get().await()

            if (!profileSnap.exists() && !userSnap.exists()) {
                return Result.failure(IllegalArgumentException("User ID not found"))
            }
            if (profileSnap.exists()) {
                batch.update(
                    profileRef,
                    mapOf(
                        "premium" to true,
                        "premiumPlan" to plan.code,
                        "premiumStartMs" to startMs,
                        "premiumEndMs" to endMs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (userSnap.exists()) {
                batch.update(
                    userRef,
                    mapOf(
                        "premium" to true,
                        "premiumPlan" to plan.code,
                        "premiumEndMs" to endMs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (!requestId.isNullOrBlank()) {
                batch.update(
                    db.collection("premium_requests").document(requestId),
                    mapOf(
                        "status" to "approved",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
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

    suspend fun adminRejectRequest(requestId: String): Result<Unit> {
        val path = "premium_requests/$requestId"
        return try {
            requireUserId()
            db.collection("premium_requests").document(requestId).update(
                mapOf(
                    "status" to "rejected",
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

    suspend fun adminRevokePremium(targetUserId: String): Result<Unit> {
        val cleanUid = targetUserId.trim()
        val path = "profiles/$cleanUid"
        return try {
            requireUserId()
            val batch = db.batch()
            val profileRef = db.collection("profiles").document(cleanUid)
            val userRef = db.collection("users").document(cleanUid)
            val profileSnap = profileRef.get().await()
            val userSnap = userRef.get().await()
            if (profileSnap.exists()) {
                batch.update(
                    profileRef,
                    mapOf(
                        "premium" to false,
                        "premiumPlan" to "",
                        "premiumStartMs" to 0L,
                        "premiumEndMs" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (userSnap.exists()) {
                batch.update(
                    userRef,
                    mapOf(
                        "premium" to false,
                        "premiumPlan" to "",
                        "premiumEndMs" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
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

    private fun logStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    data class PagedProfiles(
        val profiles: List<UserProfile>,
        val rawCount: Int
    )

    private data class MatchTuple(
        val uidA: String,
        val nameA: String,
        val photoA: String,
        val uidB: String,
        val nameB: String,
        val photoB: String
    )
}
