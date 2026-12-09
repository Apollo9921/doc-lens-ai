package com.apollo9921.doclensai.domain.repository

import android.net.Uri
import com.apollo9921.doclensai.domain.model.DocumentItem

interface DocumentsRepository {
    suspend fun getDocuments(category: String? = null): Result<List<DocumentItem>>
    suspend fun uploadDocument(
        uri: Uri,
        fallbackFileName: String = "scan.pdf",
        fallbackMimeType: String = "application/pdf",
    ): Result<String>
}