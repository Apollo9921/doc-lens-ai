package com.apollo9921.doclensai.data.mapper

import com.apollo9921.doclensai.data.dto.DocumentItemDTO
import com.apollo9921.doclensai.domain.model.DocumentItem

fun DocumentItemDTO.toDocumentItem(): DocumentItem {
    return DocumentItem(
        documentId = documentId,
        title = title,
        merchant = merchant,
        purchaseDate = purchaseDate,
        totalAmount = totalAmount,
        currency = currency,
        category = category
    )
}

fun DocumentItem.toDocumentItemDTO(): DocumentItemDTO {
    return DocumentItemDTO(
        documentId = documentId,
        title = title,
        merchant = merchant,
        purchaseDate = purchaseDate,
        totalAmount = totalAmount,
        currency = currency,
        category = category
    )
}