package com.bdzilnik.crm.data.remote

import com.bdzilnik.crm.BuildConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

object Network {
    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            // Загальний ліміт на весь виклик, включно з DNS (connectTimeout на DNS не діє).
            .callTimeout(20, TimeUnit.SECONDS)
            .apply {
                if (BuildConfig.DEBUG) addInterceptor(
                    HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC)
                )
            }
            .build()
    }

    private fun retrofit(baseUrl: String): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    /**
     * Виконує мережевий виклик з жорстким лімітом часу на рівні корутини.
     * Потрібно, бо зависле системне DNS-розв'язання OkHttp перервати не може.
     */
    suspend fun <T> call(timeoutMs: Long = 20_000, block: suspend () -> T): Result<T> =
        try {
            Result.success(kotlinx.coroutines.withTimeout(timeoutMs) { block() })
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            Result.failure(java.io.IOException("Сервер не відповідає (тайм-аут)"))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    val novaPoshta: NovaPoshtaApi by lazy { retrofit("https://api.novaposhta.ua/").create(NovaPoshtaApi::class.java) }
    val nbu: NbuApi by lazy { retrofit("https://bank.gov.ua/").create(NbuApi::class.java) }
}
