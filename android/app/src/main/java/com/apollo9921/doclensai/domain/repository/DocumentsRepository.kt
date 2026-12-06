package com.apollo9921.doclensai.domain.repository

import com.apollo9921.doclensai.domain.model.DocumentItem

interface DocumentsRepository {
    suspend fun getDocuments(category: String? = null): Result<List<DocumentItem>>
}