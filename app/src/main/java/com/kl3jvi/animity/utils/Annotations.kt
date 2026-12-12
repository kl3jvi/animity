package com.kl3jvi.animity.utils

import javax.inject.Qualifier

@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class RetrofitClient

@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class Apollo

@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class CustomDispatcher

@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class GithubRetrofitClient
