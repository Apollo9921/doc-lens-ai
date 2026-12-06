package com.apollo9921.doclensai.domain.repository

import com.apollo9921.doclensai.domain.interfaces.ChatStreamEvent
import kotlinx.coroutines.flow.Flow

interface SseChatRepository {
    suspend fun streamChat(question: String, documentId: String? = null, category: String? = null): Flow<ChatStreamEvent>
}