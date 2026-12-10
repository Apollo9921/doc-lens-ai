package com.apollo9921.doclensai.domain.useCase

import android.app.Activity
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.result.ActivityResult
import androidx.activity.result.IntentSenderRequest
import com.apollo9921.doclensai.domain.repository.DocumentsRepository

class StartScanUseCase(
    private val repository: DocumentsRepository
) {
    suspend operator fun invoke(
        activity: Activity,
        scanLauncher: ManagedActivityResultLauncher<IntentSenderRequest, ActivityResult>
    ) {
        repository.startScan(
            activity = activity,
            onIntentSenderReady = { sender ->
                scanLauncher.launch(IntentSenderRequest.Builder(sender).build())
            },
            onError = { },
        )
    }
}