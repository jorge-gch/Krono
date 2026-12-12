package com.krono.app.data.backup

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json

@Singleton
class BackupJsonSerializer @Inject constructor() {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(envelope: BackupEnvelopeDto): String =
        json.encodeToString(BackupEnvelopeDto.serializer(), envelope)

    fun decode(rawJson: String): BackupEnvelopeDto =
        json.decodeFromString(BackupEnvelopeDto.serializer(), rawJson)
}
