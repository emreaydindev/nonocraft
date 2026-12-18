package com.neilb.nonocraft.domain.use_case.auth

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.VerificationCode
import com.neilb.nonocraft.domain.repository.AuthRepository

/** Mails the signed-in user a 6-digit code (D§12); at most one a minute. */
class SendVerificationCode(
    private val repository: AuthRepository
) {
    suspend operator fun invoke(): Resource<VerificationCode> = repository.sendVerificationCode()
}
