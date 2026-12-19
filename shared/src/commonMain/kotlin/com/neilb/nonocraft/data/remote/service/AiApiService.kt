package com.neilb.nonocraft.data.remote.service

import com.neilb.nonocraft.data.remote.ApiResponse
import com.neilb.nonocraft.data.remote.dto.AiBoardDto
import com.neilb.nonocraft.data.remote.dto.AiColorizeRequest
import com.neilb.nonocraft.data.remote.dto.AiGenerateRequest
import com.neilb.nonocraft.data.remote.dto.AiHintDto
import com.neilb.nonocraft.data.remote.dto.AiHintRequest
import com.neilb.nonocraft.data.remote.dto.AiPhotoRequest
import com.neilb.nonocraft.data.remote.dto.AiQuotaDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.utils.io.readUTF8Line

/** One server-sent event of `POST /ai/generate/stream`. */
data class SseEvent(val event: String, val data: String)

/** The AI endpoints (DECISIONS.md §5). Model calls can take a minute, so they get a longer timeout. */
class AiApiService(private val client: HttpClient) {

    suspend fun quota(): ApiResponse<AiQuotaDto> = client.get("ai/quota").body()

    /**
     * Reads the generation stream and hands each event to [onEvent]. A refusal before the stream
     * (quota, size, kill switch) throws like any other request.
     */
    suspend fun generateStream(request: AiGenerateRequest, onEvent: suspend (SseEvent) -> Unit) {
        client.preparePost("ai/generate/stream") {
            setBody(request)
            header(HttpHeaders.Accept, "text/event-stream")
            timeout { requestTimeoutMillis = LONG_MILLIS; socketTimeoutMillis = LONG_MILLIS }
        }.execute { response ->
            val channel = response.bodyAsChannel()
            var event = "message"
            val data = StringBuilder()
            while (true) {
                val line = channel.readUTF8Line() ?: break
                when {
                    line.isEmpty() -> {
                        if (data.isNotEmpty()) onEvent(SseEvent(event, data.toString()))
                        event = "message"
                        data.clear()
                    }
                    line.startsWith("event:") -> event = line.removePrefix("event:").trim()
                    line.startsWith("data:") -> {
                        if (data.isNotEmpty()) data.append('\n')
                        data.append(line.removePrefix("data:").trimStart())
                    }
                }
            }
            if (data.isNotEmpty()) onEvent(SseEvent(event, data.toString()))
        }
    }

    suspend fun photo(request: AiPhotoRequest): ApiResponse<AiBoardDto> =
        client.post("ai/photo") {
            setBody(request)
            timeout { requestTimeoutMillis = LONG_MILLIS; socketTimeoutMillis = LONG_MILLIS }
        }.body()

    suspend fun colorize(request: AiColorizeRequest): ApiResponse<AiBoardDto> =
        client.post("ai/colorize") {
            setBody(request)
            timeout { requestTimeoutMillis = LONG_MILLIS; socketTimeoutMillis = LONG_MILLIS }
        }.body()

    suspend fun hint(request: AiHintRequest): ApiResponse<AiHintDto> =
        client.post("ai/hint") {
            setBody(request)
            timeout { requestTimeoutMillis = LONG_MILLIS; socketTimeoutMillis = LONG_MILLIS }
        }.body()

    private companion object {
        /** The server gives a generation up to 110 s. */
        const val LONG_MILLIS = 120_000L
    }
}
