package com.everest.box.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PhoneContact(
    val id: String,
    val name: String,
    val normalizedName: String,
    val phoneNumber: String,
    val cleanNumber: String,
    val photoUri: String?,
)

/** Reads the device's phonebook and places calls via the default Android Dialer app. */
object ContactsRepository {

    suspend fun loadAll(context: Context): List<PhoneContact> = withContext(Dispatchers.IO) {
        loadAllSync(context)
    }

    /** Synchronous read for fast voice-command contact resolution. */
    fun loadAllSync(context: Context): List<PhoneContact> {
        if (!Permissions.hasContactsPermission(context)) return emptyList()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone._ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI,
        )
        val seen = HashSet<String>()
        val result = ArrayList<PhoneContact>()
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val photoIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)

                while (cursor.moveToNext()) {
                    val rawNumber = cursor.getString(numIdx)?.trim().orEmpty()
                    val clean = rawNumber.filter { it.isDigit() || it == '+' }
                    if (clean.length < 3) continue
                    val name = cursor.getString(nameIdx)?.trim().orEmpty().ifEmpty { rawNumber }
                    val dedupKey = "${name.lowercase()}|$clean"
                    if (!seen.add(dedupKey)) continue
                    result += PhoneContact(
                        id = cursor.getString(idIdx) ?: dedupKey,
                        name = name,
                        normalizedName = AppCatalog.normalize(name),
                        phoneNumber = rawNumber,
                        cleanNumber = clean,
                        photoUri = cursor.getString(photoIdx),
                    )
                }
            }
        }
        return result
    }

    /** Fuzzy-matches a spoken Vietnamese name (e.g. "anh Nam", "vợ", "Minh") against phonebook contacts. */
    fun findBestMatch(contacts: List<PhoneContact>, spokenName: String): PhoneContact? {
        val rawNorm = AppCatalog.normalize(spokenName)
        if (rawNorm.isEmpty()) return null
        val honorifics = setOf("anh", "chi", "em", "chu", "bac", "co", "di", "ong", "ba")
        val stripped = rawNorm.split(" ").filter { it !in honorifics }.joinToString(" ").trim()
        val queries = listOfNotNull(rawNorm, stripped.takeIf { it.isNotEmpty() && it != rawNorm })

        // 1. Exact full-name match
        for (q in queries) {
            contacts.firstOrNull { it.normalizedName == q }?.let { return it }
        }
        // 2. Contact name starts with spoken query or ends with spoken query (e.g. "Nguyễn Văn Nam" ends with "nam")
        for (q in queries) {
            contacts.firstOrNull { it.normalizedName.startsWith("$q ") || it.normalizedName.endsWith(" $q") }
                ?.let { return it }
        }
        // 3. Contains all spoken tokens
        for (q in queries) {
            val tokens = q.split(" ").filter { it.isNotEmpty() }
            contacts.firstOrNull { c ->
                val cTokens = c.normalizedName.split(" ")
                tokens.all { t -> cTokens.any { ct -> ct == t || ct.startsWith(t) } }
            }?.let { return it }
        }
        // 4. Substring fallback
        for (q in queries) {
            if (q.length >= 2) {
                contacts.firstOrNull { it.normalizedName.contains(q) }?.let { return it }
            }
        }
        // 5. Phonetic / Levenshtein fuzzy match for Vietnamese ASR mishearings (e.g. "Thế Anh" -> "Thế An")
        var bestContact: PhoneContact? = null
        var bestScore = Int.MAX_VALUE
        for (q in queries) {
            if (q.length < 2) continue
            val qTokens = q.split(" ").filter { it.isNotEmpty() }
            for (c in contacts) {
                val fullDist = levenshtein(q, c.normalizedName)
                val maxAllowed = if (q.length <= 4) 1 else 2
                if (fullDist <= maxAllowed && fullDist < bestScore) {
                    bestScore = fullDist
                    bestContact = c
                    continue
                }
                val cTokens = c.normalizedName.split(" ").filter { it.isNotEmpty() }
                if (qTokens.size == 1 && cTokens.isNotEmpty()) {
                    val lastDist = levenshtein(qTokens[0], cTokens.last())
                    if (lastDist <= 1 && lastDist + 1 < bestScore) {
                        bestScore = lastDist + 1
                        bestContact = c
                    }
                } else if (qTokens.size >= 2 && cTokens.size >= qTokens.size) {
                    val tail = cTokens.takeLast(qTokens.size).joinToString(" ")
                    val tailDist = levenshtein(q, tail)
                    if (tailDist <= maxAllowed && tailDist < bestScore) {
                        bestScore = tailDist
                        bestContact = c
                    }
                }
            }
        }
        return bestContact
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(curr[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            System.arraycopy(curr, 0, prev, 0, b.length + 1)
        }
        return prev[b.length]
    }

    /** Places a phone call IMMEDIATELY via Android's default Phone app (falls back to dialer if permission denied). */
    fun placeDirectCall(context: Context, phoneNumber: String): Boolean {
        val clean = phoneNumber.filter { it.isDigit() || it == '+' }
        if (clean.isEmpty()) return openInDialer(context, null)
        val action = if (Permissions.hasCallPhonePermission(context)) {
            Intent.ACTION_CALL
        } else {
            Intent.ACTION_DIAL
        }
        return runCatching {
            context.startActivity(
                Intent(action, Uri.parse("tel:$clean")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.isSuccess
    }

    /** Opens the default Phone / Dialer keypad. */
    fun openInDialer(context: Context, phoneNumber: String? = null): Boolean {
        val clean = phoneNumber?.filter { it.isDigit() || it == '+' }.orEmpty()
        val intent = if (clean.isNotEmpty()) {
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
        } else {
            Intent(Intent.ACTION_DIAL)
        }
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
    }
}
