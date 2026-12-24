package com.neilb.nonocraft.common

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

/** The button flow: unlike `GetGoogleIdOption` it also works without a Google account on the phone and after a dismissed sheet. */
fun buildGoogleCredentialRequest(): GetCredentialRequest {
    val googleIdOption = GetSignInWithGoogleOption.Builder(Constants.GOOGLE_CLIENT_ID).build()

    return GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
}

suspend fun signInWithGoogle(
    context: Context,
    credentialManager: CredentialManager,
    request: GetCredentialRequest,
): Result<String> {
    return try {
        val result = credentialManager.getCredential(request = request, context = context)
        val credential = result.credential

        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            Result.success(googleIdTokenCredential.idToken)
        } else {
            Result.failure(IllegalStateException("Unexpected credential type"))
        }
    } catch (e: GoogleIdTokenParsingException) {
        Result.failure(e)
    } catch (e: Exception) {
        Result.failure(e)
    }
}