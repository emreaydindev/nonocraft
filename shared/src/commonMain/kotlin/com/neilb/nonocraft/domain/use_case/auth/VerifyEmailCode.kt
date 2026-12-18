package com.neilb.nonocraft.domain.use_case.auth

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.repository.AuthRepository

/** Checks the 6-digit code from the e-mail (D§12). */
class VerifyEmailCode(
    private val repository: AuthRepository
) {
    suspend operator fun invoke(code: String): Resource<Boolean> {
        val digits = code.trim()
        if (digits.length != CODE_LENGTH || !digits.all(Char::isDigit)) return Resource.Error(ErrorCode.INVALID_CODE)
        return repository.verifyEmailCode(digits)
    }

    companion object {
        const val CODE_LENGTH = 6
    }
}
