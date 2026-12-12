package com.kl3jvi.animity.di

import android.content.Context
import android.net.ConnectivityManager
import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.network.okHttpClient
import com.chuckerteam.chucker.api.ChuckerCollector
import com.chuckerteam.chucker.api.ChuckerInterceptor
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.perf.FirebasePerformance
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.kl3jvi.animity.BuildConfig
import com.kl3jvi.animity.analytics.Performance
import com.kl3jvi.animity.data.network.anilist_service.AniListGraphQlClient
import com.kl3jvi.animity.data.network.general.UpdateClient
import com.kl3jvi.animity.data.network.general.UpdateService
import com.kl3jvi.animity.data.network.interceptor.AniListRateLimitInterceptor
import com.kl3jvi.animity.data.network.interceptor.HeaderInterceptor
import com.kl3jvi.animity.domain.repositories.PersistenceRepository
import com.kl3jvi.animity.settings.Settings
import com.kl3jvi.animity.utils.Apollo
import com.kl3jvi.animity.utils.Constants.Companion.ANILIST_API_URL
import com.kl3jvi.animity.utils.GithubRetrofitClient
import com.kl3jvi.animity.utils.RetrofitClient
import com.kl3jvi.animity.utils.setGenericDns
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

@InstallIn(SingletonComponent::class)
@Module
object NetworkModule {
    @Provides
    @Singleton
    fun provideCacheInterceptor(
        @ApplicationContext context: Context,
    ): Cache {
        val cacheSize = 10 * 1024 * 1024 // 10 MB
        return Cache(context.cacheDir, cacheSize.toLong())
    }

    @Provides
    @Singleton
    @Apollo
    fun provideOkHttpClient(
        interceptor: ChuckerInterceptor,
        headerInterceptor: HeaderInterceptor,
        rateLimitInterceptor: AniListRateLimitInterceptor,
    ): OkHttpClient =
        OkHttpClient.Builder()
            // Outermost, so a retried request goes through the header interceptor again.
            .addInterceptor(rateLimitInterceptor)
            .addInterceptor(headerInterceptor)
            .apply { if (BuildConfig.DEBUG) addDebugLogging(HttpLoggingInterceptor.Level.HEADERS) }
            .addInterceptor(interceptor)
            .connectTimeout(40, TimeUnit.SECONDS).readTimeout(40, TimeUnit.SECONDS)
            .writeTimeout(40, TimeUnit.SECONDS).build()

    @Provides
    @Singleton
    @RetrofitClient
    fun provideRetrofitOkHttpClient(
        settings: Settings,
        chuckerInterceptor: ChuckerInterceptor,
        cache: Cache,
    ): OkHttpClient =
        OkHttpClient.Builder().apply {
            if (BuildConfig.DEBUG) addDebugLogging(HttpLoggingInterceptor.Level.BASIC)
        }.cache(cache)
            .addInterceptor { chain ->
                var request = chain.request()
                request =
                    request.newBuilder().header("Cache-Control", "public, max-age=" + 2678400)
                        .build()
                chain.proceed(request)
            }
            .addInterceptor(chuckerInterceptor)
            .setGenericDns(settings)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()

    @Provides
    @Singleton
    @GithubRetrofitClient
    fun provideRetrofitGithubOkHttpClient(): OkHttpClient =
        OkHttpClient.Builder().apply {
            if (BuildConfig.DEBUG) addDebugLogging(HttpLoggingInterceptor.Level.BASIC)
        }
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()

    @Provides
    @Singleton
    @Named("github")
    fun provideRetrofitGithub(
        @GithubRetrofitClient okHttpClient: OkHttpClient,
    ): Retrofit =
        Retrofit.Builder()
            .baseUrl("https://raw.githubusercontent.com")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()


    @Provides
    @Singleton
    fun provideApolloClient(
        @Apollo okHttpClient: OkHttpClient,
    ): ApolloClient =
        ApolloClient.Builder()
            .serverUrl(ANILIST_API_URL)
            .okHttpClient(okHttpClient)
            .build()

    @Provides
    @Singleton
    fun provideAniListGraphQlClient(
        apolloClient: ApolloClient,
        @RetrofitClient okHttpClient: OkHttpClient,
        performance: Performance,
    ): AniListGraphQlClient = AniListGraphQlClient(apolloClient, okHttpClient, performance)

    @Provides
    @Singleton
    fun provideChucker(
        @ApplicationContext context: Context,
    ): ChuckerInterceptor =
        ChuckerInterceptor.Builder(context)
            .collector(ChuckerCollector(context))
            .maxContentLength(250000L)
            .redactHeaders(emptySet())
            .alwaysReadResponseBody(false)
            .build()

    @Singleton
    @Provides
    fun provideConnectivityManager(
        @ApplicationContext context: Context,
    ): ConnectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    @Singleton
    @Provides
    fun provideFirebaseInstance(): FirebaseRemoteConfig = FirebaseRemoteConfig.getInstance()

    @Provides
    @Singleton
    fun provideUpdateClient(service: UpdateService): UpdateClient = UpdateClient(service)

    @Provides
    @Singleton
    fun provideUpdateService(
        @Named("github") retrofit: Retrofit,
    ): UpdateService = retrofit.create(UpdateService::class.java)

    @Provides
    @Singleton
    fun provideFirebaseApp(
        @ApplicationContext context: Context,
    ): FirebaseApp? {
        return FirebaseApp.initializeApp(context)
    }

    @Provides
    @Singleton
    fun provideFirebaseAnalytics(
        @ApplicationContext context: Context,
    ): FirebaseAnalytics = FirebaseAnalytics.getInstance(context)

    @Provides
    @Singleton
    fun provideFirebasePerformance(): FirebasePerformance = FirebasePerformance.getInstance()

    private fun OkHttpClient.Builder.addDebugLogging(level: HttpLoggingInterceptor.Level) =
        addInterceptor(
            HttpLoggingInterceptor().apply {
                this.level = level
            },
        )
}
