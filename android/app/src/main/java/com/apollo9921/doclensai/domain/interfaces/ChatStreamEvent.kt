package com.apollo9921.doclensai.domain.interfaces

sealed interface ChatStreamEvent {
    data class Token(val text: String) : ChatStreamEvent
    data class Sources(val rawJson: String) : ChatStreamEvent
    data object Done : ChatStreamEvent
    data class Error(val message: String) : ChatStreamEvent
}