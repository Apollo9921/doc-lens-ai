package com.apollo9921.doclensai.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class DocumentUploader(
    private val context: Context,
    private val baseUrl: String = "http://192.168.1.68:8000",
    private val okHttpClient: OkHttpClient = OkHttpClient(),
) {
    suspend fun uploadDocument(
        uri: Uri,
        fallbackFileName: String = "scan.pdf",
        fallbackMimeType: String = "application/pdf",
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
                val bodyStr = response.body?.string().orEmpty()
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
}