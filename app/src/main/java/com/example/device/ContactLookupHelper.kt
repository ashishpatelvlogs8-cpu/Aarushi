package com.example.device

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

object ContactLookupHelper {

    fun hasContactsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasCallPhonePermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasPhoneStatePermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun lookupDisplayNameByPhoneNumber(context: Context, rawPhoneNumber: String?): String? {
        if (!hasContactsPermission(context)) return null
        val cleanedNumber = rawPhoneNumber?.trim().orEmpty()
        val hasDigits = cleanedNumber.any { it.isDigit() }
        if (!hasDigits) return null

        val lookupUri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(cleanedNumber),
        )
        val projection = arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME)

        return runCatching {
            context.contentResolver.query(lookupUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
                    if (idx >= 0) {
                        cursor.getString(idx)?.trim()?.takeIf { it.isNotBlank() }
                    } else {
                        null
                    }
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    fun lookupByName(context: Context, queryName: String): ContactMatchEvaluation {
        if (!hasContactsPermission(context) || queryName.isBlank()) {
            return ContactMatchEvaluation(bestMatch = null, tiedCandidates = emptyList())
        }

        val contacts = mutableListOf<ContactEntry>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.TIMES_CONTACTED} DESC",
            )?.use { cursor ->
                val nameCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val displayName = if (nameCol >= 0) cursor.getString(nameCol)?.trim().orEmpty() else ""
                    val rawNumber = if (numCol >= 0) cursor.getString(numCol)?.trim().orEmpty() else ""
                    val cleanNumber = rawNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
                    if (displayName.isNotBlank() && cleanNumber.isNotBlank()) {
                        contacts.add(ContactEntry(displayName = displayName, phoneNumber = cleanNumber))
                    }
                }
            }
        }

        return ContactNameMatcher.evaluate(queryName = queryName, contacts = contacts)
    }
}
