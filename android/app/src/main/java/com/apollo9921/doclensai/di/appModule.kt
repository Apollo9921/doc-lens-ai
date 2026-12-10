package com.apollo9921.doclensai.di

import com.apollo9921.doclensai.data.repository.DocumentsRepositoryImpl
import com.apollo9921.doclensai.data.repository.SseChatRepositoryImpl
import com.apollo9921.doclensai.domain.repository.DocumentsRepository
import com.apollo9921.doclensai.domain.repository.SseChatRepository
import com.apollo9921.doclensai.domain.useCase.ExtractPDFUseCase
import com.apollo9921.doclensai.domain.useCase.GetDocumentsUseCase
import com.apollo9921.doclensai.domain.useCase.StartScanUseCase
import com.apollo9921.doclensai.domain.useCase.UploadDocumentUseCase
import com.apollo9921.doclensai.presentation.DocLensViewModel
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import java.util.concurrent.TimeUnit

val networkModule = module {
    single {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.SECONDS)
            .build()
    }
}

val repositoryModule = module {
    single<DocumentsRepository> { DocumentsRepositoryImpl(context = androidContext(), okHttpClient = get()) }
    single<SseChatRepository> { SseChatRepositoryImpl(okHttpClient = get()) }
}

val viewModelModule = module {
    viewModel { DocLensViewModel(get(), get(), get(), get()) }
}

val useCaseModule = module {
    factory { GetDocumentsUseCase(get()) }
    factory { UploadDocumentUseCase(get()) }
    factory { StartScanUseCase(get()) }
    factory { ExtractPDFUseCase(get()) }
}