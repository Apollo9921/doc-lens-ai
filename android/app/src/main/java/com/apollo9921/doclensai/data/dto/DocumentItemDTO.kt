package com.apollo9921.doclensai.data.dto

data class DocumentItemDTO(
    val documentId: String,
    val title: String,
    val merchant: String?,
    val purchaseDate: String?,
    val totalAmount: Double?,
    val currency: String,
    val category: String,
)