package com.apollo9921.doclensai.domain.useCase

import com.apollo9921.doclensai.domain.model.DocumentItem
import com.apollo9921.doclensai.domain.repository.DocumentsRepository

class GetDocumentsUseCase(
    private val repository: DocumentsRepository
) {
    suspend operator fun invoke(category: String? = null): Result<List<DocumentItem>> {
        return repository.getDocuments(category)
    }
}