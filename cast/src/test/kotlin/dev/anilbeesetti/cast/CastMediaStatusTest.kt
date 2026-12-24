package dev.anilbeesetti.cast

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class CastMediaStatusTest {
    @Test
    fun exposesReceiverStateAndConvertsSecondsToMilliseconds() {
        val status = Json.parseToJsonElement(
            """{"playerState":"IDLE","idleReason":"FINISHED","currentTime":1.25,"media":{"duration":4.5}}""",
        ).jsonObject.toMediaStatus()

        assertEquals(
            CastMediaStatus(
                CastPlaybackState.IDLE,
                1250,
                4500,
                CastIdleReason.FINISHED,
            ),
            status,
        )
    }

    @Test
    fun toleratesUnknownStateAndMissingOrInvalidTiming() {
        val status = Json.parseToJsonElement(
            """{"playerState":"FUTURE_STATE","idleReason":"FUTURE_REASON","currentTime":-1}""",
        ).jsonObject.toMediaStatus()

        assertEquals(
            CastMediaStatus(
                CastPlaybackState.UNKNOWN,
                null,
                null,
                CastIdleReason.UNKNOWN,
            ),
            status,
        )
    }
}
