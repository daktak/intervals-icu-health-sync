package icu.intervals.healthsync

import icu.intervals.healthsync.icu.IntervalsClient
import icu.intervals.healthsync.icu.UploadResult
import icu.intervals.healthsync.model.WellnessEntry
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class IntervalsClientTest {

    @get:Rule
    val server: MockWebServer = MockWebServer()

    private fun client(apiKey: String = "test-key"): IntervalsClient =
        IntervalsClient(apiKey, server.url("/").toString().trimEnd('/'), OkHttpClient())

    @Test
    fun uploadsPayloadWithBasicAuth() {
        server.enqueue(MockResponse().setResponseCode(200).setBody("[]"))

        val result = client().putWellnessBulk(
            listOf(
                WellnessEntry(id = "2026-10-08", weight = 69.5, restingHR = 48L),
                WellnessEntry(id = "2026-10-07", sleepSecs = 25_200L),
            )
        )

        assertTrue(result is UploadResult.Success)
        assertEquals(2, (result as UploadResult.Success).dayCount)

        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        assertEquals("/api/v1/athlete/0/wellness-bulk", request.path!!)
        assertEquals(Credentials.basic("API_KEY", "test-key"), request.getHeader("Authorization"))
        assertTrue(request.getHeader("Content-Type")!!.startsWith("application/json"))

        val body = JSONArray(request.body.readUtf8())
        assertEquals(2, body.length())

        val first = body.getJSONObject(0)
        assertEquals("2026-10-08", first.getString("id"))
        assertEquals(69.5, first.getDouble("weight"), 0.0)
        assertEquals(48, first.getInt("restingHR"))
        assertFalse(first.has("hrv"))

        val second = body.getJSONObject(1)
        assertEquals("2026-10-07", second.getString("id"))
        assertEquals(25_200, second.getInt("sleepSecs"))
        assertFalse(second.has("weight"))
    }

    @Test
    fun reportsHttpFailureWithBody() {
        server.enqueue(MockResponse().setResponseCode(401).setBody("unauthorized"))

        val result = client().putWellnessBulk(
            listOf(WellnessEntry(id = "2026-10-08", weight = 70.0))
        )

        assertTrue(result is UploadResult.Failure)
        result as UploadResult.Failure
        assertEquals(401, result.code)
        assertEquals("unauthorized", result.body)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsEmptyEntryList() {
        client().putWellnessBulk(emptyList())
    }

    @Test
    fun getWellnessReturnsRecordsById() {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                [
                  {"id":"2026-10-06","restingHR":49,"weight":70.0},
                  {"id":"2026-10-07","restingHR":null}
                ]
                """.trimIndent(),
            ),
        )

        val result = client().getWellness(LocalDate.of(2026, 10, 6), LocalDate.of(2026, 10, 7))

        assertEquals(2, result.size)
        assertEquals(49, result["2026-10-06"]!!.getInt("restingHR"))
        assertTrue(result["2026-10-07"]!!.isNull("restingHR"))

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/v1/athlete/0/wellness", request.requestUrl!!.encodedPath)
        assertEquals("2026-10-06", request.requestUrl!!.queryParameter("oldest"))
        assertEquals("2026-10-07", request.requestUrl!!.queryParameter("newest"))
        assertEquals(Credentials.basic("API_KEY", "test-key"), request.getHeader("Authorization"))
    }

    @Test
    fun getWellnessPropagatesHttpErrors() {
        server.enqueue(MockResponse().setResponseCode(502).setBody("bad gateway"))

        var thrown: Exception? = null
        try {
            client().getWellness(LocalDate.of(2026, 10, 6), LocalDate.of(2026, 10, 7))
        } catch (e: Exception) {
            thrown = e
        }

        assertTrue(thrown != null && thrown!!.message!!.contains("502"))
    }
}
