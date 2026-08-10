/**
 * 验证行为边界 B4.1-B4.5：Retrofit 接口的请求路径与 JSON 字段映射契约。
 *
 * 路径须与 docs/api.md 一致；下划线字段名到 Kotlin 属性的映射不得改变；
 * 每个接口一次调用只产生一个请求（无轮询、无分页）。
 */
package com.kytech.mylinguo.wordbook

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import com.kytech.mylinguo.wordbook.data.SenseObjectKey
import com.kytech.mylinguo.wordbook.data.WordBookApi

class WordBookApiContractTest {

    private lateinit var server: MockWebServer
    private lateinit var api: WordBookApi

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(WordBookApi::class.java)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun enqueue(body: String) {
        server.enqueue(MockResponse().setBody(body))
    }

    @Test
    fun `B4_1 单词书列表走 GET api word-books`() = runTest {
        enqueue("[]")

        api.getWordBooks()

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/word-books", request.path)
    }

    @Test
    fun `B4_2 书内内容走 GET api word-books 带 id 的 words`() = runTest {
        enqueue("""{"word_book":{"id":1,"name":"n"},"entries":[]}""")

        api.getWordBookContents(7)

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/word-books/7/words", request.path)
    }

    @Test
    fun `B4_3 单词词义走 GET api words 带 id 的 senses`() = runTest {
        enqueue("""{"word":{"id":1,"text":"t","normalized_text":"t","language_code":"en"},"senses":[]}""")

        api.getWordSenses(9)

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/words/9/senses", request.path)
    }

    @Test
    fun `B4_4 书内内容的下划线字段全部正确映射`() = runTest {
        enqueue(
            """
            {
              "word_book": {"id": 1, "name": "四级核心", "description": "desc"},
              "entries": [{
                "entry_id": 11,
                "learning_definition": "你好",
                "position": 3,
                "note": "备注",
                "word": {"id": 2, "text": "hello", "normalized_text": "hello", "language_code": "en"},
                "senses": [{
                  "id": 4,
                  "definition": "你好",
                  "phonetic": "/həˈloʊ/",
                  "part_of_speech": "int.",
                  "example": "Hello!",
                  "position": 5,
                  "object_keys": [{
                    "id": 6,
                    "object_key": "audio/hello.mp3",
                    "object_type": "audio",
                    "mime_type": "audio/mpeg",
                    "position": 7
                  }]
                }]
              }]
            }
            """.trimIndent()
        )

        val contents = api.getWordBookContents(1)

        assertEquals(1L, contents.wordBook.id)
        assertEquals("四级核心", contents.wordBook.name)
        assertEquals("desc", contents.wordBook.description)

        val entry = contents.entries.single()
        assertEquals(11L, entry.entryId)
        assertEquals("你好", entry.learningDefinition)
        assertEquals(3, entry.position)
        assertEquals("备注", entry.note)

        assertEquals(2L, entry.word.id)
        assertEquals("hello", entry.word.text)
        assertEquals("hello", entry.word.normalizedText)
        assertEquals("en", entry.word.languageCode)

        val sense = entry.senses.single()
        assertEquals(4L, sense.id)
        assertEquals("你好", sense.definition)
        assertEquals("/həˈloʊ/", sense.phonetic)
        assertEquals("int.", sense.partOfSpeech)
        assertEquals("Hello!", sense.example)
        assertEquals(5, sense.position)

        val objectKey = sense.objectKeys.single()
        assertEquals(6L, objectKey.id)
        assertEquals("audio/hello.mp3", objectKey.objectKey)
        assertEquals("audio", objectKey.objectType)
        assertEquals("audio/mpeg", objectKey.mimeType)
        assertEquals(7, objectKey.position)
    }

    @Test
    fun `B4_4 可空字段缺省时映射为 null`() = runTest {
        enqueue(
            """
            {
              "word": {"id": 1, "text": "t", "normalized_text": "t", "language_code": "en"},
              "senses": [{"id": 2, "definition": "d", "phonetic": "p", "position": 0, "object_keys": []}]
            }
            """.trimIndent()
        )

        val sense = api.getWordSenses(1).senses.single()

        assertNull(sense.partOfSpeech)
        assertNull(sense.example)
        assertEquals(emptyList<SenseObjectKey>(), sense.objectKeys)
    }

    @Test
    fun `B4_5 一次调用只产生一个请求`() = runTest {
        enqueue("[]")

        api.getWordBooks()

        assertEquals(1, server.requestCount)
    }
}
