package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Channel
import com.example.data.nearby.OsmStoreRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("鮮奶週報", appName)
    }

    @Test
    fun `parseOverpassJsonStrict handles node and way center and sorts by distance`() {
        val repo = OsmStoreRepository()
        val sampleJson = """
            {
              "version": 0.6,
              "elements": [
                {
                  "type": "way",
                  "id": 2001,
                  "center": { "lat": 25.0485, "lon": 121.5190 },
                  "tags": {
                    "shop": "supermarket",
                    "name": "全聯福利中心 館前店",
                    "addr:city": "臺北市",
                    "addr:district": "中正區",
                    "addr:street": "館前路",
                    "addr:housenumber": "12"
                  }
                },
                {
                  "type": "node",
                  "id": 1001,
                  "lat": 25.0479,
                  "lon": 121.5171,
                  "tags": {
                    "shop": "convenience",
                    "brand": "7-Eleven",
                    "name": "7-ELEVEN 站前門市"
                  }
                },
                {
                  "type": "node",
                  "id": 3001,
                  "lat": 25.0478,
                  "lon": 121.5170,
                  "tags": {
                    "shop": "supermarket",
                    "name": "一般雜貨店"
                  }
                }
              ]
            }
        """.trimIndent()

        val result = repo.parseOverpassJsonStrict(sampleJson, 25.0478, 121.5170)
        assertTrue(result.isSuccess)
        val stores = result.getOrThrow()
        assertEquals(2, stores.size)
        assertEquals(Channel.SEVEN_ELEVEN, stores[0].channel)
        assertNull(stores[0].address)
        assertEquals(Channel.PX_MART, stores[1].channel)
        assertEquals("臺北市中正區館前路12號", stores[1].address)
        assertTrue(stores[0].distanceMeters <= stores[1].distanceMeters)
    }

    @Test
    fun `parseOverpassJsonStrict fails cleanly on remark timeout`() {
        val repo = OsmStoreRepository()
        val timeoutJson = """
            {
              "version": 0.6,
              "remark": "runtime error: Query timed out in \"around\" at line 3 after 30 seconds.",
              "elements": []
            }
        """.trimIndent()

        val result = repo.parseOverpassJsonStrict(timeoutJson, 25.0478, 121.5170)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("Overpass"))
    }
}
