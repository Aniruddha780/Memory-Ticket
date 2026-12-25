package com.example.data.chat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/**
 * Lightweight on-device contact suggestion read from [ContactsContract].
 * Raw contact phone numbers never leave the device — only salted SHA-256 hashes
 * are compared against registered profiles to find friends already on Ticket Memories.
 */
data class DeviceContactSuggestion(
    val id: String,
    val displayName: String,
    val phoneNumber: String,
    val phoneHash: String = "",
    val photoUri: String = ""
)

object DeviceContactsHelper {

    private const val HASH_DOMAIN_PREFIX = "tm_phone_v1:"

    fun hasReadContactsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * Normalizes a phone number by keeping digits (last 10 digits for cross-country matching)
     * and returns a lowercase 64-character SHA-256 hex digest.
     * Returns null if fewer than 7 digits are present.
     */
    fun hashPhoneNumber(rawNumber: String): String? {
        val digits = rawNumber.filter { it.isDigit() }
        if (digits.length < 7) return null
        val normalized = if (digits.length > 10) digits.takeLast(10) else digits
        val digest = MessageDigest.getInstance("SHA-256")
            .digest((HASH_DOMAIN_PREFIX + normalized).toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    suspend fun loadSuggestedContacts(
        context: Context,
        limit: Int = 120
    ): List<DeviceContactSuggestion> = withContext(Dispatchers.IO) {
        if (!hasReadContactsPermission(context)) return@withContext emptyList()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
            ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
        )

        val seenKeys = HashSet<String>()
        val results = ArrayList<DeviceContactSuggestion>()

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val photoUriIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
                val photoThumbIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)

                while (cursor.moveToNext() && results.size < limit) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                    val rawNumber = if (numIdx >= 0) cursor.getString(numIdx)?.trim().orEmpty() else ""
                    if (name.isBlank() || rawNumber.isBlank()) continue

                    val phoneHash = hashPhoneNumber(rawNumber).orEmpty()
                    val dedupeKey = phoneHash.ifBlank { name.lowercase() }
                    if (!seenKeys.add(dedupeKey)) continue

                    val contactId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else dedupeKey
                    val fullPhoto = if (photoUriIdx >= 0) cursor.getString(photoUriIdx)?.trim().orEmpty() else ""
                    val thumbPhoto = if (photoThumbIdx >= 0) cursor.getString(photoThumbIdx)?.trim().orEmpty() else ""
                    val photoUri = fullPhoto.ifBlank { thumbPhoto }
                    results.add(
                        DeviceContactSuggestion(
                            id = "${contactId}_${rawNumber.takeLast(4)}",
                            displayName = name,
                            phoneNumber = rawNumber,
                            phoneHash = phoneHash,
                            photoUri = photoUri
                        )
                    )
                }
            }
        }
        results
    }
}
