package com.sazumi.chatto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val sazumi_json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

private val sazumi_uuid = Regex("^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$")
private val sazumi_sealed_path = Regex("^[0-9a-f-]{36}/(chat|story)/[0-9a-f-]{36}$")

fun isUuid(sazumi_value: String) = sazumi_uuid.matches(sazumi_value)

@Serializable
data class SealedInfo(
    @SerialName("path") val sazumi_path: String,
    @SerialName("key") val sazumi_key: String,
    @SerialName("nonce") val sazumi_nonce: String,
    @SerialName("hash") val sazumi_hash: String,
    @SerialName("size") val sazumi_size: Int,
) {
    val sazumi_name get() = sazumi_path.substringAfterLast('/')

    fun belongsTo(sazumi_owner: String) =
        sazumi_sealed_path.matches(sazumi_path) && sazumi_path.startsWith("$sazumi_owner/") && sazumi_size in 1..20_971_520
}

@Serializable
data class Payload(
    @SerialName("id") val sazumi_id: String,
    @SerialName("type") val sazumi_type: String,
    @SerialName("chat") val sazumi_chat: String,
    @SerialName("at") val sazumi_at: Long,
    @SerialName("text") val sazumi_text: String = "",
    @SerialName("file") val sazumi_file: SealedInfo? = null,
    @SerialName("reply") val sazumi_reply: String = "",
    @SerialName("target") val sazumi_target: String = "",
    @SerialName("on") val sazumi_on: Boolean = true,
    @SerialName("ids") val sazumi_ids: List<String> = emptyList(),
    @SerialName("status") val sazumi_status: Int = 0,
    @SerialName("seconds") val sazumi_seconds: Int = 0,
    @SerialName("wave") val sazumi_wave: List<Int> = emptyList(),
    @SerialName("width") val sazumi_width: Int = 0,
    @SerialName("height") val sazumi_height: Int = 0,
    @SerialName("name") val sazumi_name: String = "",
    @SerialName("members") val sazumi_members: List<String> = emptyList(),
    @SerialName("left") val sazumi_left: Boolean = false,
    @SerialName("kind") val sazumi_kind: String = "",
    @SerialName("color") val sazumi_color: Int = 0,
    @SerialName("turn") val sazumi_turn: Int = 0,
    @SerialName("link") val sazumi_link: Link? = null,
)

fun encode(sazumi_payload: Payload) = sazumi_json.encodeToString(Payload.serializer(), sazumi_payload)

fun decode(sazumi_text: String): Payload? =
    runCatching { sazumi_json.decodeFromString(Payload.serializer(), sazumi_text) }.getOrNull()?.takeIf { isUuid(it.sazumi_id) }

fun encodeInfo(sazumi_info: SealedInfo?) =
    if (sazumi_info == null) "" else sazumi_json.encodeToString(SealedInfo.serializer(), sazumi_info)

fun decodeInfo(sazumi_text: String): SealedInfo? =
    if (sazumi_text.isEmpty()) null else runCatching { sazumi_json.decodeFromString(SealedInfo.serializer(), sazumi_text) }.getOrNull()

object Status {
    const val sazumi_waiting = 0
    const val sazumi_sent = 1
    const val sazumi_delivered = 2
    const val sazumi_seen = 3

    fun raise(sazumi_old: Int, sazumi_ticks: List<Int>) = maxOf(sazumi_old, sazumi_ticks.minOrNull() ?: sazumi_old)
}
