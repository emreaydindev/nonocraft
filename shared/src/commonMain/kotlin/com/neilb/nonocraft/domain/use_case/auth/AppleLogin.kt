package com.neilb.nonocraft.domain.use_case.auth

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.AuthResult
import com.neilb.nonocraft.domain.repository.AuthRepository

/** Sign in with Apple (iOS): the identity token from AuthenticationServices; counts as verified (D§12). */
class AppleLogin(
    private val repository: AuthRepository
) {
    suspend operator fun invoke(identityToken: String, fullName: String?): Resource<AuthResult> =
        repository.appleLogin(identityToken, fullName)
}
