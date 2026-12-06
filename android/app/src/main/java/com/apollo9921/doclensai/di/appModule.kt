package com.apollo9921.doclensai.di

import com.apollo9921.doclensai.data.repository.DocumentsRepositoryImpl
import com.apollo9921.doclensai.domain.repository.DocumentsRepository
import com.apollo9921.doclensai.presentation.DocLensViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val repositoryModule = module {
    single<DocumentsRepository> { DocumentsRepositoryImpl(get(), get()) }
}

val viewModelModule = module {
    viewModel { DocLensViewModel(get()) }
}

val useCaseModule = module {

}