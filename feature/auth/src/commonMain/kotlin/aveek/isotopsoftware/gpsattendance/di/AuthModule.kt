package aveek.isotopsoftware.gpsattendance.di

import aveek.isotopsoftware.gpsattendance.api.AuthApi
import aveek.isotopsoftware.gpsattendance.auth.domain.SignInUseCase
import aveek.isotopsoftware.gpsattendance.auth.presentation.LoginViewModel
import aveek.isotopsoftware.gpsattendance.data.repository.AuthRepoImpl
import aveek.isotopsoftware.gpsattendance.domain.repository.AuthRepo
import aveek.isotopsoftware.gpsattendance.domain.usecases.AuthenticationUseCase
import aveek.isotopsoftware.gpsattendance.viewmodel.AuthenticationViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Auth feature bindings, declared in shared code so Android and iOS get the same graph. */
val authModule = module {
    single { AuthApi(get()) }
    single<AuthRepo> { AuthRepoImpl(get()) }
    factory { AuthenticationUseCase(get()) }
    viewModelOf(::AuthenticationViewModel)
    factory { SignInUseCase(get(), get()) }
    viewModelOf(::LoginViewModel)
}
