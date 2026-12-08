package com.bdzilnik.crm.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/** Єдина точка входу API Нової Пошти: https://api.novaposhta.ua/v2.0/json/ */
interface NovaPoshtaApi {
    @POST("v2.0/json/")
    suspend fun call(@Body request: NpRequest): NpResponse
}

@Serializable
data class NpRequest(
    val apiKey: String,
    val modelName: String,
    val calledMethod: String,
    val methodProperties: JsonObject,
)

@Serializable
data class NpResponse(
    val success: Boolean = false,
    val data: JsonArray = JsonArray(emptyList()),
    val errors: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
)

/** Відкритий API НБУ, ключ не потрібен. */
interface NbuApi {
    @GET("NBUStatService/v1/statdirectory/exchange?json")
    suspend fun rate(@Query("valcode") code: String = "USD"): List<NbuRate>
}

@Serializable
data class NbuRate(
    val r030: Int = 0,
    val txt: String = "",
    val rate: Double,
    val cc: String,
    val exchangedate: String = "",
)
