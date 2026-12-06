package com.apollo9921.doclensai.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

data class DocumentItem(
    val documentId: String,
    val title: String,
    val merchant: String?,
    val purchaseDate: String?,
    val totalAmount: Double?,
    val currency: String,
    val category: String,
)

class DocumentsClient(
    private val baseUrl: String = "http://192.168.1.68:8000",
    private val okHttpClient: OkHttpClient = OkHttpClient(),
) {
    suspend fun getDocuments(category: String? = null): Result<List<DocumentItem>> =
        withContext(Dispatchers.IO) {
            try {
                val urlBuilder = "$baseUrl/api/v1/documents".toHttpUrl().newBuilder()
                if (!category.isNullOrBlank()) {
                    urlBuilder.addQueryParameter("category", category)
                }

                val request = Request.Builder()
                    .url(urlBuilder.build())
                    .get()
                    .build()

                okHttpClient.newCall(request).execute().use { response ->
                    val bodyStr = response.body.string()
                    if (!response.isSuccessful) {
                        Result.failure(IOException("Erro ${response.code}: $bodyStr"))
                    } else {
                        Result.success(parseDocuments(bodyStr))
                    }
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun parseDocuments(rawJson: String): List<DocumentItem> {
        val trimmed = rawJson.trim()
        val array = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            JSONObjectOrNull(trimmed)?.optJSONArray("documents") ?: JSONArray()
        }

        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val meta = obj.optJSONObject("metadata")
                val src = meta ?: obj

                add(
                    DocumentItem(
                        documentId = obj.optString("document_id", ""),
                        title = src.optString("title", "Sem título"),
                        merchant = src.optString("merchant")
                            .takeIf { it.isNotBlank() && it != "null" },
                        purchaseDate = src.optString("purchase_date")
                            .takeIf { it.isNotBlank() && it != "null" },
                        totalAmount = if (src.has("total_amount") && !src.isNull("total_amount")) {
                            src.optDouble("total_amount")
                        } else {
                            null
                        },
                        currency = src.optString("currency", "EUR").ifBlank { "EUR" },
                        category = src.optString("category", "Outro").ifBlank { "Outro" },
                    ),
                )
            }
        }
    }

    private fun JSONObjectOrNull(raw: String): JSONObject? =
        runCatching { JSONObject(raw) }.getOrNull()
}