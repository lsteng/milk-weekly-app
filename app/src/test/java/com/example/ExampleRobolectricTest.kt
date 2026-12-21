package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Channel
import com.example.data.nearby.OsmStoreRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun `buildOverpassQuery uses lightweight node-only query and short timeout`() {
        val repo = OsmStoreRepository()
        val ql = repo.buildOverpassQuery(25.0478, 121.5170, OsmStoreRepository.DEFAULT_SEARCH_RADIUS_METERS)
        assertTrue(ql.contains("[out:json][timeout:10];"))
        assertTrue(ql.contains("""node["shop"="convenience"](around:1200,25.0478,121.517);"""))
        assertTrue(ql.contains("""node["shop"="supermarket"](around:1200,25.0478,121.517);"""))
        assertTrue(ql.contains("out body;"))
        assertFalse(ql.contains("way["))
        assertFalse(ql.contains("relation["))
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

    @Test
    fun `parsePhotonGeoJson resolves three chains filters bus stops and distant POIs`() {
        val repo = OsmStoreRepository()
        val photonGeoJson = """
            {
              "type": "FeatureCollection",
              "features": [
                {
                  "type": "Feature",
                  "geometry": { "type": "Point", "coordinates": [121.5192, 25.0490] },
                  "properties": {
                    "osm_type": "N",
                    "osm_id": 5003,
                    "osm_key": "shop",
                    "osm_value": "convenience",
                    "name": "萊爾富 北市北車店",
                    "city": "臺北市",
                    "district": "中正區",
                    "street": "忠孝西路一段",
                    "housenumber": "49"
                  }
                },
                {
                  "type": "Feature",
                  "geometry": { "type": "Point", "coordinates": [121.5172, 25.0479] },
                  "properties": {
                    "osm_type": "N",
                    "osm_id": 5001,
                    "osm_key": "shop",
                    "osm_value": "convenience",
                    "name": "7-ELEVEN 臺北車站門市"
                  }
                },
                {
                  "type": "Feature",
                  "geometry": { "type": "Point", "coordinates": [121.5180, 25.0482] },
                  "properties": {
                    "osm_type": "N",
                    "osm_id": 5002,
                    "osm_key": "shop",
                    "osm_value": "convenience",
                    "name": "全家便利商店 站前店",
                    "street": "館前路",
                    "housenumber": "8號"
                  }
                },
                {
                  "type": "Feature",
                  "geometry": { "type": "Point", "coordinates": [121.5171, 25.0478] },
                  "properties": {
                    "osm_type": "N",
                    "osm_id": 5004,
                    "osm_key": "highway",
                    "osm_value": "bus_stop",
                    "name": "7-ELEVEN站"
                  }
                },
                {
                  "type": "Feature",
                  "geometry": { "type": "Point", "coordinates": [121.6500, 25.0478] },
                  "properties": {
                    "osm_type": "N",
                    "osm_id": 5005,
                    "osm_key": "shop",
                    "osm_value": "convenience",
                    "name": "全家 遠距離門市"
                  }
                }
              ]
            }
        """.trimIndent()

        val result = repo.parsePhotonGeoJson(photonGeoJson, 25.0478, 121.5170, maxDistanceMeters = 2500)
        assertTrue(result.isSuccess)
        val stores = result.getOrThrow()
        assertEquals(3, stores.size)
        assertEquals(Channel.SEVEN_ELEVEN, stores[0].channel)
        assertNull(stores[0].address)
        assertEquals(Channel.FAMILY_MART, stores[1].channel)
        assertEquals("館前路8號", stores[1].address)
        assertEquals(Channel.HI_LIFE, stores[2].channel)
        assertEquals("臺北市中正區忠孝西路一段49號", stores[2].address)
        assertTrue(stores[0].distanceMeters <= stores[1].distanceMeters)
        assertTrue(stores[1].distanceMeters <= stores[2].distanceMeters)
    }

    @Test
    fun `parseNominatimStoresJson resolves chains deduplicates nearby duplicates and extracts addresses`() {
        val repo = OsmStoreRepository()
        val nominatimJson = """
            [
              {
                "place_id": 9001,
                "osm_type": "node",
                "osm_id": 7001,
                "category": "shop",
                "type": "convenience",
                "lat": "25.0479",
                "lon": "121.5171",
                "name": "7-ELEVEN 館前門市",
                "display_name": "7-ELEVEN 館前門市, 館前路, 中正區, 臺北市",
                "address": {
                  "city": "臺北市",
                  "suburb": "中正區",
                  "road": "館前路",
                  "house_number": "20"
                }
              },
              {
                "place_id": 9002,
                "osm_type": "way",
                "osm_id": 7002,
                "category": "shop",
                "type": "convenience",
                "lat": "25.04791",
                "lon": "121.51711",
                "name": "7-ELEVEN 館前門市重複點"
              },
              {
                "place_id": 9003,
                "osm_type": "node",
                "osm_id": 7003,
                "class": "shop",
                "type": "convenience",
                "lat": "25.0484",
                "lon": "121.5180",
                "name": "",
                "display_name": "全家便利商店 許昌店, 許昌街, 中正區, 臺北市"
              },
              {
                "place_id": 9004,
                "osm_type": "node",
                "osm_id": 7004,
                "category": "shop",
                "type": "convenience",
                "lat": "25.0491",
                "lon": "121.5188",
                "name": "Hi-Life 萊爾富 公園店"
              }
            ]
        """.trimIndent()

        val result = repo.parseNominatimStoresJson(nominatimJson, 25.0478, 121.5170, maxDistanceMeters = 2500)
        assertTrue(result.isSuccess)
        val stores = result.getOrThrow()
        assertEquals(3, stores.size)
        assertEquals(Channel.SEVEN_ELEVEN, stores[0].channel)
        assertEquals("臺北市中正區館前路20號", stores[0].address)
        assertEquals(Channel.FAMILY_MART, stores[1].channel)
        assertEquals("全家便利商店 許昌店", stores[1].name)
        assertNull(stores[1].address)
        assertEquals(Channel.HI_LIFE, stores[2].channel)
        assertTrue(stores[0].distanceMeters <= stores[1].distanceMeters)
        assertTrue(stores[1].distanceMeters <= stores[2].distanceMeters)
    }

    @Test
    fun `buildStoreCacheKey rounds coordinates stably`() {
        val repo = OsmStoreRepository()
        assertEquals("25.048,121.517", repo.buildStoreCacheKey(25.047812, 121.517045))
    }
}
