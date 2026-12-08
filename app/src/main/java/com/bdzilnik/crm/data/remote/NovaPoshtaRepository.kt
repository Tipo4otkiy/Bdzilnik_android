package com.bdzilnik.crm.data.remote

import com.bdzilnik.crm.BuildConfig
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.IOException

/** Населений пункт із довідника Нової Пошти. */
data class NpCity(
    val title: String,          // «м. Харків»
    val subtitle: String,       // «Харківська обл.»
    val settlementRef: String,  // Ref населеного пункту (для індексу)
    val deliveryCityRef: String // DeliveryCity (для відділень)
) {
    val fullName get() = if (subtitle.isBlank()) title else "$title - $subtitle"
}

data class NpTracking(val status: String, val code: String) {
    /** Коди 9, 10, 11 — відправлення отримано (як у веб-версії). */
    val delivered get() = code in setOf("9", "10", "11") || status.lowercase().contains("одержано")
    val notFound get() = code == "3"
}

/**
 * Обгортка над єдиною точкою API Нової Пошти (F-02).
 * Методи довідника адрес і трекінгу працюють і без ключа API;
 * ключ (local.properties → NP_API_KEY) лише знімає ліміти.
 */
class NovaPoshtaRepository(private val apiKey: String = BuildConfig.NP_API_KEY) {

    private suspend fun request(model: String, method: String, props: JsonObject): JsonArray {
        val res = Network.novaPoshta.call(NpRequest(apiKey, model, method, props))
        if (!res.success) throw IOException(res.errors.joinToString().ifBlank { "Помилка API Нової Пошти" })
        return res.data
    }

    private fun JsonObject.str(key: String) = this[key]?.jsonPrimitive?.contentOrNull.orEmpty()

    /** Пошук населеного пункту за назвою або поштовим індексом. */
    suspend fun searchCities(query: String, limit: Int = 20): Result<List<NpCity>> = Network.call {
        val data = request("Address", "searchSettlements", buildJsonObject {
            put("CityName", query.trim()); put("Limit", limit.toString())
        })
        val addresses = data.firstOrNull()?.jsonObject?.get("Addresses")?.jsonArray ?: JsonArray(emptyList())
        addresses.map { it.jsonObject }.map { a ->
            val type = a.str("SettlementTypeCode").trimEnd('.')
            val area = a.str("Area").takeIf { it.isNotBlank() }?.let { "$it обл." }
            val region = a.str("Region").takeIf { it.isNotBlank() }?.let { "$it р-н" }
            NpCity(
                title = listOf(type.takeIf { it.isNotBlank() }?.let { "$it." }, a.str("MainDescription")).filterNotNull().joinToString(" "),
                subtitle = listOfNotNull(area, region).joinToString(", "),
                settlementRef = a.str("Ref"),
                deliveryCityRef = a.str("DeliveryCity"),
            )
        }
    }

    /** Індекс Укрпошти для обраного населеного пункту (поле Index1 довідника НП). */
    suspend fun indexForCity(settlementRef: String): Result<String?> = Network.call {
        val data = request("Address", "getSettlements", buildJsonObject { put("Ref", settlementRef) })
        data.firstOrNull()?.jsonObject?.let { it.str("Index1").ifBlank { it.str("Index2") } }?.ifBlank { null }
    }

    /** Відділення / поштомати НП у місті з фільтром за номером або адресою. */
    suspend fun warehouses(deliveryCityRef: String, query: String): Result<List<String>> = Network.call {
        val data = request("Address", "getWarehouses", buildJsonObject {
            put("CityRef", deliveryCityRef); put("FindByString", query.trim()); put("Limit", "20")
        })
        data.map { it.jsonObject.str("Description") }.filter { it.isNotBlank() }
    }

    /** Статус відправлення НП за номером ТТН. */
    suspend fun track(ttn: String): Result<NpTracking> = Network.call {
        val data = request("TrackingDocument", "getStatusDocuments", buildJsonObject {
            put("Documents", buildJsonArray { add(buildJsonObject { put("DocumentNumber", ttn) }) })
        })
        val d = data.firstOrNull()?.jsonObject ?: throw IOException("Порожня відповідь")
        NpTracking(d.str("Status"), d.str("StatusCode"))
    }

    companion object {
        /** ТТН Нової Пошти — 14 цифр; інакше вважаємо штрихкодом Укрпошти. */
        fun isNovaPoshtaTtn(ttn: String) = Regex("^\\d{14}$").matches(ttn.replace(" ", ""))

        fun publicTrackingUrl(ttn: String): String = if (isNovaPoshtaTtn(ttn))
            "https://tracking.novaposhta.ua/#/uk/?en=$ttn"
        else "https://track.ukrposhta.ua/tracking_UA.html?barcode=$ttn"
    }
}
