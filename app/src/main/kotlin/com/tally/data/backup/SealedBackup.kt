package com.tally.data.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.text.Normalizer
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * An export file that only a password can open (ADR-0016). The [salt] and
 * [iterations] are not secret: they are what a new phone needs, with the
 * password, to make the same key again. The byte fields are Base64 text.
 */
@Serializable
private data class SealedBackup(
    val format: String,
    val version: Int,
    val iterations: Int,
    val salt: String,
    val iv: String,
    val data: String,
)

/** What opening a sealed file gave. */
internal sealed interface OpenResult {
    data class Ok(val json: String) : OpenResult

    /** The password is wrong, or the file is damaged. The encryption can't tell which. */
    data object WrongPassword : OpenResult

    data object Invalid : OpenResult

    /** Written by a later version of the app than this one. */
    data object TooNew : OpenResult
}

private const val FORMAT = "spendwise-encrypted"
private const val VERSION = 1

/** The number that OWASP (Open Worldwide Application Security Project) gives for PBKDF2 with SHA-256. */
private const val ITERATIONS = 600_000

/** A damaged or hostile file must not keep the phone busy for minutes. */
private const val MAX_ITERATIONS = 5_000_000
private const val SALT_BYTES = 16
private const val KEY_BITS = 256
private const val TAG_BITS = 128
private const val CIPHER = "AES/GCM/NoPadding"

private val sealedJson = Json { ignoreUnknownKeys = true }

internal fun newSalt(): ByteArray = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }

/** Slow on purpose, so that guessing passwords is slow too. Call it off the main thread. */
internal fun backupKey(
    password: String,
    salt: ByteArray,
    iterations: Int = ITERATIONS,
): SecretKey {
    // Two keyboards can give the same accented letter as different characters.
    val typed = Normalizer.normalize(password, Normalizer.Form.NFC).toCharArray()
    val spec = PBEKeySpec(typed, salt, iterations, KEY_BITS)
    val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    return SecretKeySpec(bytes, "AES")
}

/** Encrypts [json] with a [key] that [backupKey] made from [salt]. */
internal fun seal(
    json: String,
    key: SecretKey,
    salt: ByteArray,
): String {
    val cipher = Cipher.getInstance(CIPHER).apply { init(Cipher.ENCRYPT_MODE, key) }
    val data = cipher.doFinal(json.encodeToByteArray())
    val file = SealedBackup(FORMAT, VERSION, ITERATIONS, salt.toBase64(), cipher.iv.toBase64(), data.toBase64())
    return sealedJson.encodeToString(file)
}

internal fun isSealed(text: String): Boolean = parse(text) != null

internal fun openSealed(
    text: String,
    password: String,
): OpenResult {
    val file = parse(text)
    return when {
        file == null || file.iterations !in 1..MAX_ITERATIONS -> OpenResult.Invalid
        file.version > VERSION -> OpenResult.TooNew
        else ->
            try {
                val key = backupKey(password, file.salt.fromBase64(), file.iterations)
                val cipher = Cipher.getInstance(CIPHER)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, file.iv.fromBase64()))
                OpenResult.Ok(cipher.doFinal(file.data.fromBase64()).decodeToString())
            } catch (_: GeneralSecurityException) {
                OpenResult.WrongPassword
            } catch (_: IllegalArgumentException) {
                // Text that is not Base64, or an empty salt.
                OpenResult.Invalid
            }
    }
}

private fun parse(text: String): SealedBackup? =
    try {
        sealedJson.decodeFromString<SealedBackup>(text).takeIf { it.format == FORMAT }
    } catch (_: IllegalArgumentException) {
        null
    }

internal fun ByteArray.toBase64(): String = Base64.getEncoder().encodeToString(this)

internal fun String.fromBase64(): ByteArray = Base64.getDecoder().decode(this)
