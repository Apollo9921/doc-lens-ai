package com.apollo9921.doclensai.domain.useCase

import android.content.Intent
import android.net.Uri
import com.apollo9921.doclensai.domain.repository.DocumentsRepository

class ExtractPDFUseCase(
    private val repository: DocumentsRepository
) {
    suspend operator fun invoke(data: Intent?): Uri {
        return repository.extractPdfUri(data)
    }
}