package com.my.dialer.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Coroutine-backed Android ContentResolver repository with SecurityException safety.
 */
object DialerRepository {

    suspend fun loadCallLog(context: Context, limit: Int = 200): List<CallLogItem> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (app.checkSelfPermission(Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
            return@withContext emptyList()
        }
        val list = mutableListOf<CallLogItem>()
        try {
            val projection = arrayOf(
                CallLog.Calls._ID,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.NUMBER,
                CallLog.Calls.DATE,
                CallLog.Calls.TYPE,
                CallLog.Calls.CACHED_PHOTO_URI,
                CallLog.Calls.DURATION
            )
            app.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { cur ->
                while (cur.moveToNext() && list.size < limit) {
                    val rawType = cur.getInt(4)
                    val type = when (rawType) {
                        CallLog.Calls.MISSED_TYPE,
                        CallLog.Calls.REJECTED_TYPE,
                        CallLog.Calls.BLOCKED_TYPE -> CallType.MISSED
                        CallLog.Calls.INCOMING_TYPE -> CallType.INCOMING
                        else -> CallType.OUTGOING
                    }
                    list.add(
                        CallLogItem(
                            id = cur.getString(0) ?: continue,
                            name = cur.getString(1)?.trim().orEmpty(),
                            phone = cur.getString(2)?.trim().orEmpty(),
                            timestamp = cur.getLong(3),
                            type = type,
                            photoUri = cur.getString(5),
                            durationSeconds = cur.getLong(6).coerceAtLeast(0L)
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        } catch (_: Exception) {
            return@withContext emptyList()
        }
        list
    }

    suspend fun loadContacts(context: Context): List<ContactItem> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (app.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return@withContext emptyList()
        }
        val map = LinkedHashMap<String, ContactItem>()
        try {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.PHOTO_URI
            )
            app.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE NOCASE ASC"
            )?.use { cur ->
                while (cur.moveToNext()) {
                    val id = cur.getString(0) ?: continue
                    val name = cur.getString(1)?.trim().orEmpty()
                    val phone = cur.getString(2)?.trim().orEmpty()
                    if (name.isEmpty() || phone.isEmpty()) continue
                    val key = "${name.lowercase()}_${DialerFormatter.normalizeNumber(phone)}"
                    if (!map.containsKey(key)) {
                        map[key] = ContactItem(id = id, name = name, phone = phone, photoUri = cur.getString(3))
                    }
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        } catch (_: Exception) {
            return@withContext emptyList()
        }
        map.values.toList()
    }

    suspend fun deleteCallLogEntry(context: Context, id: String): Boolean = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (app.checkSelfPermission(Manifest.permission.WRITE_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
            return@withContext false
        }
        return@withContext try {
            app.contentResolver.delete(
                CallLog.Calls.CONTENT_URI,
                "${CallLog.Calls._ID} = ?",
                arrayOf(id)
            ) > 0
        } catch (_: Exception) {
            false
        }
    }

    suspend fun clearAllCallLog(context: Context): Boolean = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (app.checkSelfPermission(Manifest.permission.WRITE_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
            return@withContext false
        }
        return@withContext try {
            app.contentResolver.delete(CallLog.Calls.CONTENT_URI, null, null) >= 0
        } catch (_: Exception) {
            false
        }
    }

    fun resolveCallerInfo(context: Context, number: String, fallbackName: String): Pair<String, String?> {
        if (number.isBlank()) return fallbackName to null
        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return fallbackName to null
        }
        return runCatching {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME, ContactsContract.PhoneLookup.PHOTO_URI),
                null,
                null,
                null
            )?.use { cur ->
                if (cur.moveToFirst()) {
                    val resolvedName = cur.getString(0)?.takeIf { it.isNotBlank() } ?: fallbackName
                    val photo = cur.getString(1)
                    return@runCatching resolvedName to photo
                }
            }
            fallbackName to null
        }.getOrDefault(fallbackName to null)
    }
}
