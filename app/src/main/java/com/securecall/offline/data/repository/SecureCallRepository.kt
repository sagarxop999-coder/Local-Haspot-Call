package com.securecall.offline.data.repository

import com.securecall.offline.data.local.CallHistoryDao
import com.securecall.offline.data.local.CallHistoryEntity
import com.securecall.offline.data.local.ContactNicknameDao
import com.securecall.offline.data.local.ContactNicknameEntity
import com.securecall.offline.model.CallDirection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SecureCallRepository(
    private val callHistoryDao: CallHistoryDao,
    private val nicknameDao: ContactNicknameDao
) {
    val callHistory: Flow<List<CallHistoryEntity>> = callHistoryDao.observeCallHistory()

    val nicknamesMap: Flow<Map<String, String>> = nicknameDao.observeNicknames().map { list ->
        list.associate { it.peerKey to it.customNickname }
    }

    suspend fun recordCall(
        peerDisplayName: String,
        peerNickname: String,
        direction: CallDirection,
        durationSeconds: Long,
        wasEncrypted: Boolean
    ) {
        callHistoryDao.insertCall(
            CallHistoryEntity(
                peerDisplayName = peerDisplayName,
                peerNickname = peerNickname,
                direction = direction.name,
                durationSeconds = durationSeconds,
                wasEncrypted = wasEncrypted
            )
        )
    }

    suspend fun deleteCall(id: Long) = callHistoryDao.deleteCallById(id)

    suspend fun clearCallHistory() = callHistoryDao.clearAll()

    suspend fun saveNickname(peerDisplayName: String, nickname: String) {
        val key = normalizePeerKey(peerDisplayName)
        if (key.isBlank()) return
        val cleanNick = nickname.trim()
        if (cleanNick.isEmpty()) {
            nicknameDao.deleteNickname(key)
        } else {
            nicknameDao.upsertNickname(
                ContactNicknameEntity(
                    peerKey = key,
                    customNickname = cleanNick
                )
            )
        }
    }

    companion object {
        fun normalizePeerKey(displayName: String): String =
            displayName.trim().lowercase()

        fun isValidPhoneNumber(raw: String): Boolean {
            val cleaned = raw.trim().replace(" ", "").replace("-", "")
            if (cleaned.isEmpty()) return false
            val digits = if (cleaned.startsWith("+")) cleaned.drop(1) else cleaned
            return digits.length in 7..15 && digits.all { it.isDigit() }
        }
    }
}
