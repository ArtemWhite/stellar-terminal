package com.artemwhite.client.adapters.driven.nasa
import com.artemwhite.client.adapters.driven.nasa.NasaClient
import com.artemwhite.client.adapters.driven.nasa.NasaCollection
import com.artemwhite.client.adapters.driven.nasa.NasaCollectionBody
import com.artemwhite.client.adapters.driven.nasa.NasaItem
import com.artemwhite.client.adapters.driven.nasa.NasaItemData
import com.artemwhite.client.adapters.driven.nasa.NasaLink

import com.artemwhite.client.testutil.respondJson
import com.artemwhite.client.testutil.testJson
import io.ktor.client.engine.mock.MockEngine
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class NasaClientTest {

    private fun link(href: String, rel: String = "preview", render: String = "image") =
        NasaLink(href = href, rel = rel, render = render)

    private fun collectionJson(links: List<NasaLink>, mediaType: String = "image"): String {
        val item = NasaItem(
            data = listOf(NasaItemData(title = "T", description = "D", nasa_id = "n", media_type = mediaType)),
            links = links,
        )
        return testJson.encodeToString(NasaCollection(collection = NasaCollectionBody(items = listOf(item))))
    }

    @Test
    fun returnsImageOnValidResponse() = runTest {
        val engine = MockEngine { respondJson(collectionJson(listOf(link("https://e.com/a~thumb.jpg")))) }
        val image = NasaClient(engine, null).searchImage("mars")
        assertEquals("T", image?.title)
        assertEquals("https://e.com/a~thumb.jpg", image?.imageUrl)
    }

    @Test
    fun returnsNullOnNon2xx() = runTest {
        val engine = MockEngine {
            respondJson(collectionJson(listOf(link("https://e.com/a~thumb.jpg"))), HttpStatusCode.InternalServerError)
        }
        assertNull(NasaClient(engine, null).searchImage("mars"))
    }

    @Test
    fun returnsNullOnEmptyItems() = runTest {
        val body = testJson.encodeToString(NasaCollection(collection = NasaCollectionBody(items = emptyList())))
        val engine = MockEngine { respondJson(body) }
        assertNull(NasaClient(engine, null).searchImage("mars"))
    }

    @Test
    fun returnsNullOnBlankQueryWithoutNetwork() = runTest {
        val engine = MockEngine { error("engine should not be called for a blank query") }
        assertNull(NasaClient(engine, null).searchImage("   "))
    }

    @Test
    fun prefersLargeOverMediumOverSmallOverThumb() = runTest {
        val links = listOf(
            link("https://e.com/a~thumb.jpg"),
            link("https://e.com/a~small.jpg"),
            link("https://e.com/a~medium.jpg"),
            link("https://e.com/a~large.jpg"),
        )
        val engine = MockEngine { respondJson(collectionJson(links)) }
        assertEquals("https://e.com/a~large.jpg", NasaClient(engine, null).searchImage("mars")?.imageUrl)
    }

    @Test
    fun skipsOrigTifInFavorOfRenderableSuffix() = runTest {
        val links = listOf(
            link("https://e.com/a~orig.tif"),
            link("https://e.com/a~thumb.jpg"),
        )
        val engine = MockEngine { respondJson(collectionJson(links)) }
        assertEquals("https://e.com/a~thumb.jpg", NasaClient(engine, null).searchImage("mars")?.imageUrl)
    }

    @Test
    fun returnsNullWhenOnlyNonRenderableImage() = runTest {
        val engine = MockEngine { respondJson(collectionJson(listOf(link("https://e.com/a~orig.tif")))) }
        assertNull(NasaClient(engine, null).searchImage("mars"))
    }

    @Test
    fun skipsNonImageMediaType() = runTest {
        val video = NasaItem(
            data = listOf(NasaItemData(title = "V", description = "", nasa_id = "v", media_type = "video")),
            links = listOf(link("https://e.com/v~thumb.jpg")),
        )
        val image = NasaItem(
            data = listOf(NasaItemData(title = "I", description = "", nasa_id = "i", media_type = "image")),
            links = listOf(link("https://e.com/i~thumb.jpg")),
        )
        val body = testJson.encodeToString(NasaCollection(collection = NasaCollectionBody(items = listOf(video, image))))
        val engine = MockEngine { respondJson(body) }
        assertEquals("https://e.com/i~thumb.jpg", NasaClient(engine, null).searchImage("mars")?.imageUrl)
    }

    @Test
    fun rethrowsCancellationException() = runTest {
        val engine = MockEngine { throw CancellationException("cancelled") }
        val exception: CancellationException? = try {
            NasaClient(engine, null).searchImage("mars")
            null
        } catch (e: CancellationException) {
            e
        }
        assertIs<CancellationException>(exception)
    }
}
