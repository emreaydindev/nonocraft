package com.neilb.nonocraft.domain.model

/** A verification code was mailed to [email] (or the e-mail was already verified). */
data class VerificationCode(
    val alreadyVerified: Boolean,
    val email: String?,
    val expiresInSeconds: Int,
    val resendAfterSeconds: Int,
)
