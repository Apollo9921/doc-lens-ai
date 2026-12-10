package com.apollo9921.doclensai.data.repository

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import com.apollo9921.doclensai.data.dto.DocumentItemDTO
import com.apollo9921.doclensai.data.mapper.toDocumentItem
import com.apollo9921.doclensai.domain.model.DocumentItem
import com.apollo9921.doclensai.domain.repository.DocumentsRepository
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.RESULT_FORMAT_PDF
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.SCANNER_MODE_FULL
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

class DocumentsRepositoryImpl(
    private val context: Context,
    private val baseUrl: String = "http://192.168.1.68:8000",
    private val okHttpClient: OkHttpClient = OkHttpClient(),
): DocumentsRepository {
    override suspend fun getDocuments(category: String?): Result<List<DocumentItem>> =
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

    override suspend fun uploadDocument(
        uri: Uri,
        fallbackFileName: String,
        fallbackMimeType: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val contentResolver = context.contentResolver
            val mimeType = contentResolver.getType(uri) ?: fallbackMimeType
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IOException("Não foi possível ler o ficheiro selecionado."))

            if (bytes.isEmpty()) {
                return@withContext Result.failure(IOException("O ficheiro está vazio."))
            }

            val requestBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    name = "file",
                    filename = fallbackFileName,
                    body = bytes.toRequestBody(mimeType.toMediaTypeOrNull()),
                )
                .build()

            val request = Request.Builder()
                .url("$baseUrl/api/v1/documents")
                .post(requestBody)
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                val bodyStr = response.body.string()
                if (!response.isSuccessful) {
                    Result.failure(IOException("Erro ${response.code}: $bodyStr"))
                } else {
                    Result.success(bodyStr)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun startScan(
        activity: Activity,
        onIntentSenderReady: (IntentSender) -> Unit,
        onError: (Exception) -> Unit
    ) {
        val options = GmsDocumentScannerOptions.Builder()
            .setScannerMode(SCANNER_MODE_FULL)
            .setGalleryImportAllowed(true)
            .setResultFormats(RESULT_FORMAT_PDF)
            .build()

        val scanner = GmsDocumentScanning.getClient(options)

        scanner.getStartScanIntent(activity)
            .addOnSuccessListener { intentSender -> onIntentSenderReady(intentSender) }
            .addOnFailureListener { exception -> onError(exception) }
    }

    override suspend fun extractPdfUri(data: Intent?): Uri {
        val result = GmsDocumentScanningResult.fromActivityResultIntent(data)
        return result?.pdf?.uri ?: Uri.EMPTY
    }

    private fun parseDocuments(rawJson: String): List<DocumentItem> {
        val trimmed = rawJson.trim()
        val array = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            jSONObjectOrNull(trimmed)?.optJSONArray("documents") ?: JSONArray()
        }

        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val meta = obj.optJSONObject("metadata")
                val src = meta ?: obj

                add(
                    DocumentItemDTO(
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
                    ).toDocumentItem(),
                )
            }
        }
    }

    private fun jSONObjectOrNull(raw: String): JSONObject? =
        runCatching { JSONObject(raw) }.getOrNull()
}