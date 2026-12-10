package com.apollo9921.doclensai.domain.repository

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import com.apollo9921.doclensai.domain.model.DocumentItem

interface DocumentsRepository {
    suspend fun getDocuments(category: String? = null): Result<List<DocumentItem>>
    suspend fun uploadDocument(
        uri: Uri,
        fallbackFileName: String = "scan.pdf",
        fallbackMimeType: String = "application/pdf",
    ): Result<String>

    suspend fun startScan(
        activity: Activity,
        onIntentSenderReady: (IntentSender) -> Unit,
        onError: (Exception) -> Unit,
    )

    suspend fun extractPdfUri(data: Intent?): Uri
}