package com.example.data.chat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight on-device contact suggestion read from [ContactsContract].
 * Contact data never leaves the device — it is only matched locally against
 * already-loaded directory profiles or used to launch the user's own Invite chooser.
 */
data class DeviceContactSuggestion(
    val id: String,
    val displayName: String,
    val phoneNumber: String,
    val photoUri: String = ""
)

object DeviceContactsHelper {

    fun hasReadContactsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

    suspend fun loadSuggestedContacts(
        context: Context,
        limit: Int = 60
    ): List<DeviceContactSuggestion> = withContext(Dispatchers.IO) {
        if (!hasReadContactsPermission(context)) return@withContext emptyList()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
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
                val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)

                while (cursor.moveToNext() && results.size < limit) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                    val rawNumber = if (numIdx >= 0) cursor.getString(numIdx)?.trim().orEmpty() else ""
                    if (name.isBlank() || rawNumber.isBlank()) continue

                    val dedupeKey = name.lowercase()
                    if (!seenKeys.add(dedupeKey)) continue

                    val contactId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else dedupeKey
                    val photoUri = if (photoIdx >= 0) cursor.getString(photoIdx).orEmpty() else ""
                    results.add(
                        DeviceContactSuggestion(
                            id = "${contactId}_${rawNumber.takeLast(4)}",
                            displayName = name,
                            phoneNumber = rawNumber,
                            photoUri = photoUri
                        )
                    )
                }
            }
        }
        results
    }
}
