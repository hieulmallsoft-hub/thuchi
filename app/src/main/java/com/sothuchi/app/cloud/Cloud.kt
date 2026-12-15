package com.sothuchi.app.cloud

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.Source
import com.sothuchi.app.BuildConfig
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class Account(
    val uid: String,
    val email: String,
    val name: String = "",
    /** Signs in with a password (otherwise with Google). */
    val hasPassword: Boolean = false,
    val verified: Boolean = false,
)

/** The account's copy of the data: the backup JSON, and a counter that goes up with every write. */
data class Remote(val json: String, val revision: Long)

/** Someone else wrote to the account between reading it and writing. Read again and decide again. */
class RemoteChanged : Exception()

/** The data no longer fits in one Firestore document. */
class TooBig : Exception()

/**
 * Everything that talks to Firebase: accounts, and one document per person holding their data.
 * Only usable when [ready]; a build without google-services.json has no Firebase project to talk to.
 */
class Cloud(context: Context) {
    private val app: FirebaseApp? = init(context.applicationContext)
    val ready: Boolean get() = app != null

    private val auth by lazy { FirebaseAuth.getInstance(app!!) }
    private val db by lazy { FirebaseFirestore.getInstance(app!!) }

    private fun init(context: Context): FirebaseApp? {
        val emulator = BuildConfig.FIREBASE_EMULATOR
        val existing = FirebaseApp.getApps(context).firstOrNull()
        if (emulator.isEmpty()) return existing ?: FirebaseApp.initializeApp(context)
        if (existing != null) return existing
        // Local emulators: a "demo-" project exists nowhere, so nothing can reach real servers.
        val app = FirebaseApp.initializeApp(
            context,
            FirebaseOptions.Builder().setProjectId("demo-sothuchi").setApiKey("fake-api-key").setApplicationId("1:1:android:1").build(),
        )
        FirebaseAuth.getInstance(app).useEmulator(emulator, 9099)
        FirebaseFirestore.getInstance(app).apply {
            useEmulator(emulator, 8080)
            // No disk cache: the phone's own database is the offline copy, and sync must see what the server has.
            firestoreSettings = FirebaseFirestoreSettings.Builder(firestoreSettings)
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build()
        }
        return app
    }

    // ---- Accounts

    /** Bumped after a change to the profile, which Firebase does not announce by itself. */
    private val profileChanges = MutableStateFlow(0)

    fun account(): Flow<Account?> = if (!ready) flowOf(null) else {
        val signedIn = callbackFlow {
            val listener = FirebaseAuth.AuthStateListener { trySend(Unit) }
            auth.addAuthStateListener(listener)
            awaitClose { auth.removeAuthStateListener(listener) }
        }
        combine(signedIn, profileChanges) { _, _ -> auth.currentUser?.account() }.distinctUntilChanged()
    }

    private fun FirebaseUser.account() = Account(
        uid, email.orEmpty(), displayName.orEmpty(),
        hasPassword = providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID },
        verified = isEmailVerified,
    )

    suspend fun signIn(email: String, password: String) { auth.signInWithEmailAndPassword(email, password).await() }

    suspend fun register(email: String, password: String) {
        auth.createUserWithEmailAndPassword(email, password).await()
        // The account works without it; the account screen offers to send it again.
        runCatching { sendVerification() }
    }

    suspend fun resetPassword(email: String) { auth.sendPasswordResetEmail(email).await() }

    /** The "web client ID" the google-services plugin writes; absent until Google sign-in is switched on. */
    private fun webClientId(context: Context): String? {
        val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        return if (id == 0) null else context.getString(id)
    }

    fun googleReady(context: Context): Boolean = ready && webClientId(context) != null

    suspend fun signInWithGoogle(activity: Activity) { auth.signInWithCredential(googleCredential(activity)).await() }

    /** Shows Google's account sheet and returns proof of the chosen account. */
    private suspend fun googleCredential(activity: Activity): AuthCredential {
        val option = GetSignInWithGoogleOption.Builder(webClientId(activity)!!).build()
        val result = CredentialManager.create(activity)
            .getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(option).build())
        val credential = result.credential
        check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
        return GoogleAuthProvider.getCredential(GoogleIdTokenCredential.createFrom(credential.data).idToken, null)
    }

    // ---- Managing the signed-in account

    private fun user(): FirebaseUser = checkNotNull(auth.currentUser) { "not signed in" }

    /** Re-reads the account from the server, e.g. to see that the email has since been confirmed. */
    suspend fun refresh() {
        user().reload().await()
        profileChanges.value++
    }

    fun verified(): Boolean = auth.currentUser?.isEmailVerified == true

    suspend fun rename(name: String) {
        user().updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name).build()).await()
        profileChanges.value++
    }

    suspend fun sendVerification() { user().sendEmailVerification().await() }

    /** Firebase wants a fresh proof of who this is before a password change or deleting the account. */
    suspend fun confirmPassword(password: String) {
        val user = user()
        user.reauthenticate(EmailAuthProvider.getCredential(user.email.orEmpty(), password)).await()
    }

    suspend fun confirmGoogle(activity: Activity) { user().reauthenticate(googleCredential(activity)).await() }

    suspend fun changePassword(current: String, new: String) {
        confirmPassword(current)
        user().updatePassword(new).await()
    }

    suspend fun signOut(context: Context) {
        auth.signOut()
        // So the next Google sign-in offers the account chooser again.
        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
    }

    /** Removes the account and its data. Call [confirmPassword] or [confirmGoogle] just before. */
    suspend fun deleteAccount() {
        val user = user()
        document(user.uid).delete().await()
        user.delete().await()
    }

    // ---- Data

    private fun document(uid: String) = db.collection("users").document(uid).collection("data").document("snapshot")

    /** Null when the account has no data yet. Asks the server, never a cache. */
    suspend fun fetch(uid: String): Remote? {
        val doc = document(uid).get(Source.SERVER).await()
        val packed = doc.getBlob("gzip") ?: return null
        return Remote(unpack(packed.toBytes()), doc.getLong("revision") ?: 0)
    }

    /** Writes only if the account is still at [expected] (0 for none yet). Needs a connection. */
    suspend fun upload(uid: String, json: String, expected: Long) {
        val packed = pack(json)
        if (packed.size > MAX_BYTES) throw TooBig()
        val ref = document(uid)
        val written = db.runTransaction { tx ->
            val revision = tx.get(ref).getLong("revision") ?: 0
            if (revision != expected) false
            else {
                tx.set(ref, mapOf("gzip" to Blob.fromBytes(packed), "revision" to revision + 1, "updatedAt" to FieldValue.serverTimestamp()))
                true
            }
        }.await()
        if (!written) throw RemoteChanged()
    }

    /** Emits whenever the account's data may have changed, including when the connection comes back. */
    fun changes(uid: String): Flow<Unit> = callbackFlow {
        val registration = document(uid).addSnapshotListener { snapshot, _ -> if (snapshot != null) trySend(Unit) }
        awaitClose { registration.remove() }
    }

    private fun pack(text: String): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(text.toByteArray()) }
        return out.toByteArray()
    }

    private fun unpack(bytes: ByteArray): String = GZIPInputStream(bytes.inputStream()).use { it.readBytes().decodeToString() }

    private companion object {
        /** A Firestore document holds 1 MiB; leave room for the other fields. */
        const val MAX_BYTES = 1_000_000
    }
}
