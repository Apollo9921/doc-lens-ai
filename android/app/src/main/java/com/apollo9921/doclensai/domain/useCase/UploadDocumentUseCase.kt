package com.apollo9921.doclensai.domain.useCase

import android.net.Uri
import com.apollo9921.doclensai.domain.repository.DocumentsRepository

class UploadDocumentUseCase(
    private val repository: DocumentsRepository
) {
    suspend operator fun invoke(uri: Uri): Result<String> {
        return repository.uploadDocument(uri = uri)
    }
}