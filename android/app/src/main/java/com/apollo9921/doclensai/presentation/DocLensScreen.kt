package com.apollo9921.doclensai.presentation

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.apollo9921.doclensai.data.DocumentScannerHelper
import com.apollo9921.doclensai.domain.model.DocumentItem
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocLensScreen(viewModel: DocLensViewModel = koinViewModel<DocLensViewModel>()) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val activity = context as? Activity
    val scannerHelper = remember { DocumentScannerHelper() }
    var questionInput by remember { mutableStateOf("") }

    val scanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val pdfUri: Uri? = scannerHelper.extractPdfUri(result.data)
            if (pdfUri != null) {
                viewModel.uploadScannedDocument(pdfUri)
            }
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.uploadScannedDocument(uri)
        }
    }

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = "Doc-Lens AI", style = MaterialTheme.typography.headlineSmall)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        if (activity != null) {
                            scannerHelper.startScan(
                                activity = activity,
                                onIntentSenderReady = { sender ->
                                    scanLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                },
                                onError = {  },
                            )
                        }
                    },
                    enabled = !state.isUploading,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Digitalizar")
                }

                OutlinedButton(
                    onClick = { pdfPickerLauncher.launch("application/pdf") },
                    enabled = !state.isUploading,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Escolher PDF")
                }
            }

            if (state.isUploading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            state.uploadStatus?.let { status ->
                Text(text = status, style = MaterialTheme.typography.bodyMedium)
            }

            state.errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            DocumentsSection(
                documents = state.documents,
                selectedCategory = state.selectedCategory,
                isLoading = state.isLoadingDocuments,
                onSelectCategory = viewModel::selectCategory,
                onRefresh = viewModel::loadDocuments,
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.messages, key = { it.id }) { message ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (message.isUser) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (message.isUser) "Tu" else "Doc-Lens AI",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Text(
                                text = message.text.ifEmpty { if (state.isStreaming) "..." else "" },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (message.sources.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    message.sources.distinctBy { it.title }.forEach { src ->
                                        AssistChip(
                                            onClick = {},
                                            label = {
                                                Text(
                                                    text = "${src.title} (${(src.score * 100).toInt()}%)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = questionInput,
                    onValueChange = { questionInput = it },
                    placeholder = { Text("Pergunta sobre os teus gastos...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        val q = questionInput
                        questionInput = ""
                        viewModel.sendQuestion(q)
                    },
                    enabled = !state.isStreaming && questionInput.isNotBlank(),
                ) {
                    Text("Enviar")
                }
            }
        }
    }
}

@Composable
private fun DocumentsSection(
    documents: List<DocumentItem>,
    selectedCategory: String?,
    isLoading: Boolean,
    onSelectCategory: (String?) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val documentCategories = listOf(
        "Eletrónica",
        "Casa e Eletrodomésticos",
        "Saúde e Bem-estar",
        "Transportes e Mobilidade",
        "Serviços e Contratos",
        "Alimentação e Lazer",
        "Outro",
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { onSelectCategory(null) },
                label = { Text("Todas") },
            )
            documentCategories.forEach { category ->
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { onSelectCategory(category) },
                    label = { Text(category) },
                )
            }
        }

        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (documents.isEmpty() && !isLoading) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (selectedCategory != null) {
                        "Sem documentos em \"$selectedCategory\"."
                    } else {
                        "Ainda não há documentos guardados."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(onClick = onRefresh) {
                    Text("Atualizar")
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(documents, key = { it.documentId.ifBlank { "${it.title}_${it.purchaseDate}" } }) { doc ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = doc.title,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                val subtitle = listOfNotNull(doc.merchant, doc.purchaseDate)
                                    .joinToString(" • ")
                                if (subtitle.isNotBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                Text(
                                    text = doc.category,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }

                            doc.totalAmount?.let { amount ->
                                Text(
                                    text = String.format(java.util.Locale.getDefault(), "%.2f %s", amount, doc.currency),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}