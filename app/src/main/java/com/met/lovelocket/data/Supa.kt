package com.met.lovelocket.data

import android.content.Context
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.time.Duration.Companion.hours

object Supa {
    // The anon key is meant to ship inside apps: row level security on the
    // database decides what each signed-in person can see.
    private const val URL = "https://swwedleeoymzubsdjjdl.supabase.co"
    private const val ANON_KEY =
        "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InN3d2VkbGVlb3ltenVic2RqamRsIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTcyNzcxNjAsImV4cCI6MjExMjg1MzE2MH0.RdOOBlFz_u-1IloMCbFmBCHtS68FDZmeGQhJaME7MaU"

    /** Email links come back to the app through lovelocket://auth (see AndroidManifest). */
    const val REDIRECT_URL = "lovelocket://auth"

    val client = createSupabaseClient(URL, ANON_KEY) {
        install(Auth) {
            scheme = "lovelocket"
            host = "auth"
        }
        install(Postgrest)
        install(Storage)
    }
}

@Serializable
data class Profile(
    val id: String,
    val name: String,
    @SerialName("pair_code") val pairCode: String,
    @SerialName("partner_id") val partnerId: String? = null,
)

@Serializable
data class Photo(
    val id: String,
    @SerialName("sender_id") val senderId: String,
    @SerialName("receiver_id") val receiverId: String,
    val path: String,
    val caption: String? = null,
    @SerialName("created_at") val createdAt: String,
) {
    val createdMillis: Long
        get() = runCatching { OffsetDateTime.parse(createdAt).toInstant().toEpochMilli() }
            .getOrDefault(System.currentTimeMillis())
}

@Serializable
private data class NewPhoto(
    @SerialName("receiver_id") val receiverId: String,
    val path: String,
    val caption: String?,
)

/** A photo with a short-lived link the image loader can open. */
data class Moment(val photo: Photo, val url: String)

object Repo {
    private val sb get() = Supa.client
    private const val BUCKET = "photos"

    fun myId(): String? = sb.auth.currentUserOrNull()?.id

    suspend fun signIn(email: String, password: String) {
        sb.auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    /** Returns true when the account is ready, false when Supabase wants the email confirmed first. */
    suspend fun signUp(name: String, email: String, password: String): Boolean {
        sb.auth.signUpWith(Email, redirectUrl = Supa.REDIRECT_URL) {
            this.email = email.trim()
            this.password = password
            data = buildJsonObject { put("name", name.trim()) }
        }
        return myId() != null
    }

    suspend fun signOut(ctx: Context) {
        runCatching { sb.auth.signOut() }
        WidgetStore.clear(ctx)
    }

    suspend fun me(): Profile? {
        val id = myId() ?: return null
        return sb.from("profiles").select { filter { eq("id", id) } }.decodeSingleOrNull()
    }

    suspend fun partnerOf(me: Profile): Profile? {
        val pid = me.partnerId ?: return null
        return sb.from("profiles").select { filter { eq("id", pid) } }.decodeSingleOrNull()
    }

    suspend fun link(code: String) {
        sb.postgrest.rpc("link_partner", buildJsonObject { put("code", code.trim().uppercase()) })
    }

    suspend fun send(jpeg: ByteArray, caption: String, partnerId: String) {
        val me = myId() ?: error("You're signed out")
        val path = "$me/${UUID.randomUUID()}.jpg"
        sb.storage.from(BUCKET).upload(path, jpeg) {
            contentType = ContentType.Image.JPEG
        }
        sb.from("photos").insert(NewPhoto(partnerId, path, caption.trim().ifBlank { null }))
    }

    suspend fun recent(limit: Long = 60): List<Photo> =
        sb.from("photos").select {
            order("created_at", Order.DESCENDING)
            limit(limit)
        }.decodeList()

    suspend fun latestReceived(): Photo? {
        val id = myId() ?: return null
        return sb.from("photos").select {
            filter { eq("receiver_id", id) }
            order("created_at", Order.DESCENDING)
            limit(1)
        }.decodeSingleOrNull()
    }

    suspend fun delete(photo: Photo) {
        sb.from("photos").delete { filter { eq("id", photo.id) } }
        runCatching { sb.storage.from(BUCKET).delete(photo.path) }
    }

    suspend fun signedUrl(path: String): String =
        sb.storage.from(BUCKET).createSignedUrl(path, 2.hours)

    suspend fun moments(photos: List<Photo>): List<Moment> = coroutineScope {
        photos.map { p -> async { Moment(p, signedUrl(p.path)) } }.awaitAll()
    }

    suspend fun download(path: String): ByteArray =
        sb.storage.from(BUCKET).downloadAuthenticated(path)
}

/** Turns errors into short sentences a person can act on. */
fun Throwable.friendly(): String {
    val raw = (this as? RestException)?.let { it.description ?: it.error }
        ?: message?.lineSequence()?.firstOrNull()
        ?: ""
    return when {
        raw.contains("Invalid login", true) || raw.contains("invalid_credentials", true) ->
            "That email and password don't match."
        raw.contains("already registered", true) || raw.contains("user_already_exists", true) ->
            "That email already has an account. Sign in instead."
        raw.contains("rate limit", true) || raw.contains("over_email_send_rate_limit", true) ->
            "Too many sign-up emails were sent in the last hour. Try again in a little while."
        raw.contains("Email not confirmed", true) ->
            "Confirm your email first, then sign in."
        raw.contains("Unable to resolve host", true) || raw.contains("timeout", true) ||
            raw.contains("failed to connect", true) ->
            "You seem to be offline. Check your connection."
        raw.isBlank() -> "Something went wrong. Try again."
        else -> raw
    }
}
