package com.neilb.nonocraft.data.remote.service

import com.neilb.nonocraft.data.remote.ApiResponse
import com.neilb.nonocraft.data.remote.dto.AdClaimDto
import com.neilb.nonocraft.data.remote.dto.AdClaimRequest
import com.neilb.nonocraft.data.remote.dto.CompleteSessionRequest
import com.neilb.nonocraft.data.remote.dto.CompletionDto
import com.neilb.nonocraft.data.remote.dto.FailResultDto
import com.neilb.nonocraft.data.remote.dto.FailSessionRequest
import com.neilb.nonocraft.data.remote.dto.HintDto
import com.neilb.nonocraft.data.remote.dto.HintRequest
import com.neilb.nonocraft.data.remote.dto.ReviveRequest
import com.neilb.nonocraft.data.remote.dto.SessionDto
import com.neilb.nonocraft.data.remote.dto.StartSessionRequest
import com.neilb.nonocraft.data.remote.dto.WalletDto
import com.neilb.nonocraft.data.remote.unitBody
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody

/** Wallet and play sessions (backend `economy` and `sessions` routes). */
class EconomyApiService(private val client: HttpClient) {

    suspend fun getWallet(localDate: String?): ApiResponse<WalletDto> =
        client.get("economy/wallet") { localDate?.let { parameter("localDate", it) } }.body()

    suspend fun startSession(puzzleId: String, request: StartSessionRequest): ApiResponse<SessionDto> =
        client.post("puzzles/$puzzleId/play") { setBody(request) }.body()

    /** An earlier session (resuming a draft): still `active` only if nothing closed it. */
    suspend fun getSession(sessionId: String): ApiResponse<SessionDto> =
        client.get("sessions/$sessionId").body()

    suspend fun complete(sessionId: String, request: CompleteSessionRequest): ApiResponse<CompletionDto> =
        client.post("sessions/$sessionId/complete") { setBody(request) }.body()

    suspend fun fail(sessionId: String, request: FailSessionRequest): ApiResponse<FailResultDto> =
        client.post("sessions/$sessionId/fail") { setBody(request) }.body()

    suspend fun abandon(sessionId: String): ApiResponse<Unit> =
        client.post("sessions/$sessionId/abandon").unitBody()

    suspend fun revive(sessionId: String, request: ReviveRequest): ApiResponse<SessionDto> =
        client.post("sessions/$sessionId/revive") { setBody(request) }.body()

    /** What the AdMob SSV callback granted for this ref (`pending` until it lands). */
    suspend fun claimAd(request: AdClaimRequest): ApiResponse<AdClaimDto> =
        client.post("economy/ads/claim") { setBody(request) }.body()

    suspend fun hint(sessionId: String, request: HintRequest): ApiResponse<HintDto> =
        client.post("sessions/$sessionId/hint") { setBody(request) }.body()
}
