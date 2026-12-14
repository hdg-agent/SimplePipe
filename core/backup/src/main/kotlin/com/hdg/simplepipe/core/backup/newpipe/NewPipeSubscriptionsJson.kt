package com.hdg.simplepipe.core.backup.newpipe

import com.hdg.simplepipe.core.backup.BackupException
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.InputStream
import java.io.OutputStream

/** NewPipe's subscriptions export: `{"app_version", "app_version_int", "subscriptions": [...]}`. */
@Serializable
internal data class NewPipeSubscriptionsFile(
    @SerialName("app_version") val appVersion: String? = null,
    @SerialName("app_version_int") val appVersionInt: Int? = null,
    val subscriptions: List<Item>,
) {
    @Serializable
    data class Item(
        @SerialName("service_id") val serviceId: Int,
        val url: String,
        val name: String,
    )
}

@OptIn(ExperimentalSerializationApi::class)
internal object NewPipeSubscriptionsJson {
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    fun read(input: InputStream): NewPipeSubscriptionsFile =
        try {
            json.decodeFromStream(input)
        } catch (exception: SerializationException) {
            throw BackupException.InvalidSubscriptionsFile(exception)
        } catch (exception: IllegalArgumentException) {
            throw BackupException.InvalidSubscriptionsFile(exception)
        }

    fun write(
        file: NewPipeSubscriptionsFile,
        output: OutputStream,
    ) {
        json.encodeToStream(file, output)
    }
}
