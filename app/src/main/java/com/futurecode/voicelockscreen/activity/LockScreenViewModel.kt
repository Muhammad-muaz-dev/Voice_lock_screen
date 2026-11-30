package com.futurecode.voicelockscreen.activity

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import com.futurecode.voicelockscreen.ui.intruder.IntruderSession
import com.futurecode.voicelockscreen.security.SecurePinStore
import com.futurecode.voicelockscreen.security.SecurePatternStore
import com.futurecode.voicelockscreen.security.SecureVoiceStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LockScreenViewModel : ViewModel() {

    private val intruderSession = IntruderSession()

    private val _unlockStatus = MutableLiveData<UnlockStatus>()
    val unlockStatus: LiveData<UnlockStatus> = _unlockStatus

    private val _lockoutTime = MutableLiveData<Long>()
    val lockoutTime: LiveData<Long> = _lockoutTime

    sealed class UnlockStatus {
        object Success : UnlockStatus()
        data class Failure(val messageRes: Int) : UnlockStatus()
        data class Lockout(val remainingTimeMs: Long, val newFailure: Boolean = true) : UnlockStatus()
    }

    fun verifyPin(context: Context, pin: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val existingLockout = SecurePinStore.getLockoutRemainingTime(context)
                if (existingLockout > 0) return@withContext UnlockStatus.Lockout(existingLockout, newFailure = false)
                val isCorrect = SecurePinStore.verifyPin(context, pin)
                if (isCorrect) {
                    UnlockStatus.Success
                } else {
                    val remaining = SecurePinStore.getLockoutRemainingTime(context)
                    if (remaining > 0) {
                        UnlockStatus.Lockout(remaining)
                    } else {
                        UnlockStatus.Failure(com.futurecode.voicelockscreen.R.string.pin_wrong)
                    }
                }
            }
            if (result != UnlockStatus.Success && (result !is UnlockStatus.Lockout || result.newFailure)) intruderSession.recordFailure(context, viewModelScope, "pin")
            _unlockStatus.value = result
        }
    }

    fun verifyPattern(context: Context, sequence: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val existingLockout = SecurePatternStore.getLockoutRemainingTime(context)
                if (existingLockout > 0) return@withContext UnlockStatus.Lockout(existingLockout, newFailure = false)
                val isCorrect = SecurePatternStore.verifyPattern(context, sequence)
                if (isCorrect) {
                    UnlockStatus.Success
                } else {
                    val remaining = SecurePatternStore.getLockoutRemainingTime(context)
                    if (remaining > 0) {
                        UnlockStatus.Lockout(remaining)
                    } else {
                        UnlockStatus.Failure(com.futurecode.voicelockscreen.R.string.pattern_wrong)
                    }
                }
            }
            if (result != UnlockStatus.Success && (result !is UnlockStatus.Lockout || result.newFailure)) intruderSession.recordFailure(context, viewModelScope, "pattern")
            _unlockStatus.value = result
        }
    }

    internal fun recordIntruderFailure(context: Context, method: String) {
        intruderSession.recordFailure(context, viewModelScope, method)
    }

    fun verifyVoice(context: Context, spoken: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                if (SecureVoiceStore.verifyPhrase(context, spoken)) {
                    UnlockStatus.Success
                } else {
                    UnlockStatus.Failure(com.futurecode.voicelockscreen.R.string.voice_try_again)
                }
            }
            if (result is UnlockStatus.Failure && spoken.isNotBlank()) recordIntruderFailure(context, "voice")
            _unlockStatus.value = result
        }
    }
}
