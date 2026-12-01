package com.example.spam_block

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.Connection
import android.telephony.PhoneNumberUtils
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

internal object CallScreeningPolicy {
    const val REPEAT_WINDOW_MILLIS = 2 * 60 * 1000L

    fun shouldBlockUnknown(
        isUnknown: Boolean,
        blockingEnabled: Boolean,
        previousCallAtMillis: Long?,
        nowMillis: Long
    ): Boolean {
        if (!isUnknown || !blockingEnabled) return false
        val isRepeatWithinWindow = previousCallAtMillis != null &&
            nowMillis >= previousCallAtMillis &&
            nowMillis - previousCallAtMillis < REPEAT_WINDOW_MILLIS
        return !isRepeatWithinWindow
    }
}

internal object ScreeningPreferences {
    const val KEY_BLOCK_UNKNOWN = "block_unknown"
    const val KEY_BLOCKED_NUMBERS = "blocked_numbers"
    const val KEY_RECENT_UNKNOWN_CALLS = "recent_unknown_calls"

    private const val FILE_NAME = "call_screening_preferences"

    fun preferences(context: android.content.Context) =
        context.getSharedPreferences(FILE_NAME, android.content.Context.MODE_PRIVATE)
}

class ScreeningService : CallScreeningService() {
    private val screeningExecutor = Executors.newSingleThreadExecutor()

    override fun onScreenCall(callDetails: Call.Details) {
        screeningExecutor.execute {
            val shouldBlock = shouldBlockCall(callDetails)
            val response = CallResponse.Builder()
                .setDisallowCall(shouldBlock)
                .setRejectCall(shouldBlock)
                .build()
            respondToCall(callDetails, response)
        }
    }

    override fun onDestroy() {
        screeningExecutor.shutdown()
        super.onDestroy()
    }

    private fun shouldBlockCall(callDetails: Call.Details): Boolean {
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) return false

        val preferences = ScreeningPreferences.preferences(this)
        val number = callDetails.handle?.schemeSpecificPart
            ?.let(PhoneNumberUtils::normalizeNumber)
            ?.takeIf(String::isNotBlank)
        val blockedNumbers = preferences.getStringSet(
            ScreeningPreferences.KEY_BLOCKED_NUMBERS,
            emptySet()
        ).orEmpty()

        val networkMarkedInvalid = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            callDetails.callerNumberVerificationStatus == Connection.VERIFICATION_STATUS_FAILED
        if (networkMarkedInvalid || (number != null && number in blockedNumbers)) {
            return true
        }

        if (!preferences.getBoolean(ScreeningPreferences.KEY_BLOCK_UNKNOWN, false)) return false

        val isUnknown = when {
            number == null -> true
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) !=
                PackageManager.PERMISSION_GRANTED -> false
            else -> !isInContacts(number)
        }
        if (!isUnknown) return false

        val now = System.currentTimeMillis()
        val previousCallAt = getAndRecordUnknownCall(preferences, number, now)
        return CallScreeningPolicy.shouldBlockUnknown(
            isUnknown = true,
            blockingEnabled = true,
            previousCallAtMillis = previousCallAt,
            nowMillis = now
        )
    }

    private fun isInContacts(number: String): Boolean {
        val lookupUri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(number)
        )
        return contentResolver.query(
            lookupUri,
            arrayOf(ContactsContract.PhoneLookup._ID),
            null,
            null,
            null
        ).use { cursor -> cursor?.moveToFirst() == true }
    }

    private fun getAndRecordUnknownCall(
        preferences: android.content.SharedPreferences,
        number: String?,
        nowMillis: Long
    ): Long? {
        if (number == null) return null

        val recentCalls = preferences.getStringSet(
            ScreeningPreferences.KEY_RECENT_UNKNOWN_CALLS,
            emptySet()
        ).orEmpty()
        var previousCallAt: Long? = null
        val updatedCalls = mutableSetOf<String>()

        recentCalls.forEach { entry ->
            val separatorIndex = entry.lastIndexOf(':')
            if (separatorIndex <= 0) return@forEach
            val savedNumber = entry.substring(0, separatorIndex)
            val savedTime = entry.substring(separatorIndex + 1).toLongOrNull() ?: return@forEach
            if (nowMillis >= savedTime && nowMillis - savedTime < CallScreeningPolicy.REPEAT_WINDOW_MILLIS) {
                updatedCalls += entry
                if (savedNumber == number) previousCallAt = savedTime
            }
        }

        updatedCalls += "$number:$nowMillis"
        preferences.edit()
            .putStringSet(ScreeningPreferences.KEY_RECENT_UNKNOWN_CALLS, updatedCalls)
            .apply()
        return previousCallAt
    }
}
