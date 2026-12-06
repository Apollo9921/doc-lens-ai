package com.apollo9921.doclensai.data.repository

import com.apollo9921.doclensai.domain.interfaces.ChatStreamEvent
import com.apollo9921.doclensai.domain.repository.SseChatRepository
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException

class SseChatRepositoryImpl(
    private val baseUrl: String = "http://192.168.1.68:8000",
    private val okHttpClient: OkHttpClient
): SseChatRepository {
    @OptIn(DelicateCoroutinesApi::class)
    override suspend fun streamChat(
        question: String,
        documentId: String?,
        category: String?,
    ): Flow<ChatStreamEvent> = callbackFlow {
        val bodyJson = JSONObject().apply {
            put("question", question)
            if (documentId != null) put("document_id", documentId)
            if (category != null) put("category", category)
        }

        val request = Request.Builder()
            .url("$baseUrl/api/v1/chat")
            .post(
                bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            )
            .header("Accept", "text/event-stream")
            .build()

        val call = okHttpClient.newCall(request)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!isClosedForSend) {
                    trySend(ChatStreamEvent.Error(e.message ?: "Erro de rede no SSE"))
                    close()
                }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { res ->
                    if (!res.isSuccessful) {
                        trySend(ChatStreamEvent.Error("HTTP ${res.code}"))
                        close()
                        return
                    }

                    val source = res.body.source()
                    var currentEvent = ""
                    try {
                        while (!source.exhausted()) {
                            val line = source.readUtf8Line() ?: break
                            when {
                                line.startsWith("event:") -> {
                                    currentEvent = line.removePrefix("event:").trim()
                                }

                                line.startsWith("data:") -> {
                                    val dataStr = line.removePrefix("data:").trim()
                                    when (currentEvent) {
                                        "token" -> {
                                            val text = JSONObject(dataStr).optString("text", "")
                                            if (text.isNotEmpty()) trySend(
                                                ChatStreamEvent.Token(
                                                    text
                                                )
                                            )
                                        }

                                        "sources" -> trySend(ChatStreamEvent.Sources(dataStr))
                                        "done" -> {
                                            trySend(ChatStreamEvent.Done)
                                            break
                                        }
                                    }
                                }
                            }
                        }
                    } catch (e: Exception) {
                        if (!isClosedForSend) {
                            trySend(ChatStreamEvent.Error(e.message ?: "Erro a ler stream SSE"))
                        }
                    } finally {
                        close()
                    }
                }
            }
        })

        awaitClose { call.cancel() }
    }.flowOn(Dispatchers.IO)
}