package com.apollo9921.doclensai.data

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.RESULT_FORMAT_PDF
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.SCANNER_MODE_FULL
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult

class DocumentScannerHelper {
    private val options = GmsDocumentScannerOptions.Builder()
        .setScannerMode(SCANNER_MODE_FULL)
        .setGalleryImportAllowed(true)
        .setResultFormats(RESULT_FORMAT_PDF)
        .build()

    private val scanner = GmsDocumentScanning.getClient(options)

    fun startScan(
        activity: Activity,
        onIntentSenderReady: (IntentSender) -> Unit,
        onError: (Exception) -> Unit,
    ) {
        scanner.getStartScanIntent(activity)
            .addOnSuccessListener { intentSender -> onIntentSenderReady(intentSender) }
            .addOnFailureListener { exception -> onError(exception) }
    }

    fun extractPdfUri(data: Intent?): Uri? {
        val result = GmsDocumentScanningResult.fromActivityResultIntent(data)
        return result?.pdf?.uri
    }
}