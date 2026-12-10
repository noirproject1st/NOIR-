package com.example.noir.core.sync

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.noir.core.model.SyncedBookmark
import com.example.noir.core.model.SyncedPlaylist
import com.example.noir.core.model.SyncedPreferences
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

class NoirCloudSyncRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth: FirebaseAuth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google before syncing.")

    fun observeSyncedPlaylists(userId: String): Flow<List<SyncedPlaylist>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session mismatch" }
        val path = "users/$uid/playlists"
        emitAll(
            db.collection("users").document(uid).collection("playlists")
                .snapshots()
                .map { snap -> snap.toObjects(SyncedPlaylist::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSyncedBookmarks(userId: String): Flow<List<SyncedBookmark>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session mismatch" }
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .snapshots()
                .map { snap -> snap.toObjects(SyncedBookmark::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncPlaylistToCloud(
        playlistId: String,
        name: String,
        description: String?,
        trackTitles: List<String>,
        smart: Boolean,
        ruleSummary: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/playlists/$playlistId"
        return try {
            val uid = requireUserId()
            val safeId = playlistId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "pl_default" }
            val ref = db.collection("users").document(uid).collection("playlists").document(safeId)
            docPath = ref.path
            val existingSnap = ref.get().await()
            if (existingSnap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "name" to name.take(100).ifBlank { "Playlist" },
                    "trackTitles" to trackTitles.take(100),
                    "smart" to smart,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!description.isNullOrBlank()) updates["description"] = description.take(300)
                if (!ruleSummary.isNullOrBlank()) updates["ruleSummary"] = ruleSummary.take(200)
                ref.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to name.take(100).ifBlank { "Playlist" },
                    "description" to description?.take(300),
                    "trackTitles" to trackTitles.take(100),
                    "smart" to smart,
                    "ruleSummary" to ruleSummary?.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncBookmarkToCloud(
        bookmarkId: String,
        mediaType: String,
        title: String,
        uriOrPath: String,
        timestampMs: Long,
        note: String?,
        collectionTag: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bookmarks/$bookmarkId"
        return try {
            val uid = requireUserId()
            val safeId = bookmarkId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "bm_default" }
            val ref = db.collection("users").document(uid).collection("bookmarks").document(safeId)
            docPath = ref.path
            val existingSnap = ref.get().await()
            if (existingSnap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "mediaType" to mediaType,
                    "title" to title.take(150).ifBlank { "Bookmark" },
                    "uriOrPath" to uriOrPath.take(500).ifBlank { "local" },
                    "timestampMs" to timestampMs.coerceAtLeast(0L),
                    "collectionTag" to collectionTag.take(60).ifBlank { "General" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!note.isNullOrBlank()) updates["note"] = note.take(500)
                ref.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "mediaType" to mediaType,
                    "title" to title.take(150).ifBlank { "Bookmark" },
                    "uriOrPath" to uriOrPath.take(500).ifBlank { "local" },
                    "timestampMs" to timestampMs.coerceAtLeast(0L),
                    "note" to note?.take(500),
                    "collectionTag" to collectionTag.take(60).ifBlank { "General" },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncPreferencesToCloud(prefs: SyncedPreferences): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/preferences/profile"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("preferences").document("profile")
            docPath = ref.path
            val existingSnap = ref.get().await()
            if (existingSnap.exists()) {
                ref.update(
                    mapOf(
                        "languageCode" to prefs.languageCode,
                        "themeMode" to prefs.themeMode,
                        "accentKey" to prefs.accentKey,
                        "glassIntensity" to prefs.glassIntensity.coerceIn(0.0, 1.0),
                        "navIconsOnly" to prefs.navIconsOnly,
                        "experienceProfile" to prefs.experienceProfile,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "languageCode" to prefs.languageCode,
                        "themeMode" to prefs.themeMode,
                        "accentKey" to prefs.accentKey,
                        "glassIntensity" to prefs.glassIntensity.coerceIn(0.0, 1.0),
                        "navIconsOnly" to prefs.navIconsOnly,
                        "experienceProfile" to prefs.experienceProfile,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchCloudPreferences(): Result<SyncedPreferences?> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/preferences/profile"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("preferences").document("profile")
            docPath = ref.path
            val snap = ref.get().await()
            Result.success(snap.toObject(SyncedPreferences::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }
}

fun attemptSilentGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onDone: () -> Unit
) {
    if (Firebase.auth.currentUser != null) {
        onSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onDone()
        return
    }
    val option = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onSuccess()
            } else {
                onDone()
            }
        } catch (_: Exception) {
            onDone()
        }
    }
}

fun launchInteractiveGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onCancelled: () -> Unit,
    onError: (String) -> Unit
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val option = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    scope.launch {
        try {
            val activity = context as? Activity
                ?: throw IllegalStateException("Google Sign-In requires an Activity context.")
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onSuccess()
            } else {
                onError("Unexpected credential type received.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onError(e.localizedMessage ?: "Sign in failed")
        }
    }
}

fun signOutNoirCloud(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onComplete: () -> Unit
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onComplete()
            }
        }
    }
}
