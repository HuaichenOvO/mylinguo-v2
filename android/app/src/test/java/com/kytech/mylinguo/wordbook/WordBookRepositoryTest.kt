/**
 * 验证行为边界 B3.1-B3.5：Repository 对后端响应的契约校验。
 *
 * 非法响应必须抛出 IllegalArgumentException（再经 B2.4 呈现为「数据格式不符合预期」）；
 * 合法响应必须原样返回，不得改写任何字段。
 */
package com.kytech.mylinguo.wordbook

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import com.kytech.mylinguo.wordbook.data.Sense
import com.kytech.mylinguo.wordbook.data.Word
import com.kytech.mylinguo.wordbook.data.WordBook
import com.kytech.mylinguo.wordbook.data.WordBookApi
import com.kytech.mylinguo.wordbook.data.WordBookContents
import com.kytech.mylinguo.wordbook.data.WordBookEntry
import com.kytech.mylinguo.wordbook.data.WordBookRepository
import com.kytech.mylinguo.wordbook.data.WordSenses

class WordBookRepositoryTest {

    private class FakeApi(
        private val books: List<WordBook> = emptyList(),
        private val contents: WordBookContents? = null,
        private val senses: WordSenses? = null,
    ) : WordBookApi {
        override suspend fun getWordBooks(): List<WordBook> = books
        override suspend fun getWordBookContents(wordBookId: Long): WordBookContents = contents!!
        override suspend fun getWordSenses(wordId: Long): WordSenses = senses!!
    }

    private fun word(id: Long = 1, text: String = "hello") =
        Word(id = id, text = text, normalizedText = "hello", languageCode = "en")

    private fun sense(
        id: Long = 1,
        definition: String = "你好",
        phonetic: String = "/həˈloʊ/",
    ) = Sense(
        id = id,
        definition = definition,
        phonetic = phonetic,
        partOfSpeech = "int.",
        example = null,
        position = 0,
        objectKeys = emptyList(),
    )

    private fun entry(
        entryId: Long = 1,
        learningDefinition: String = "你好",
        word: Word = word(),
        senses: List<Sense> = listOf(sense()),
    ) = WordBookEntry(
        entryId = entryId,
        learningDefinition = learningDefinition,
        position = 0,
        note = null,
        word = word,
        senses = senses,
    )

    private fun book(id: Long = 1, name: String = "四级核心") =
        WordBook(id = id, name = name, description = null)

    // ---- B3.1 WordBook ----

    @Test
    fun `B3_1 单词书 id 非正时抛出`() {
        val repository = WordBookRepository(FakeApi(books = listOf(book(id = 0))))
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.getWordBooks() }
        }
    }

    @Test
    fun `B3_1 单词书名称空白时抛出`() {
        val repository = WordBookRepository(FakeApi(books = listOf(book(name = "   "))))
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.getWordBooks() }
        }
    }

    // ---- B3.2 Entry ----

    @Test
    fun `B3_2 条目 entryId 非正时抛出`() {
        val contents = WordBookContents(book(), listOf(entry(entryId = 0)))
        val repository = WordBookRepository(FakeApi(contents = contents))
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.getWordBookContents(1) }
        }
    }

    @Test
    fun `B3_2 条目学习释义空白时抛出`() {
        val contents = WordBookContents(book(), listOf(entry(learningDefinition = "")))
        val repository = WordBookRepository(FakeApi(contents = contents))
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.getWordBookContents(1) }
        }
    }

    // ---- B3.3 Word ----

    @Test
    fun `B3_3 单词 id 非正时抛出`() {
        val senses = WordSenses(word(id = -1), listOf(sense()))
        val repository = WordBookRepository(FakeApi(senses = senses))
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.getWordSenses(1) }
        }
    }

    @Test
    fun `B3_3 单词文本空白时抛出`() {
        val senses = WordSenses(word(text = " "), listOf(sense()))
        val repository = WordBookRepository(FakeApi(senses = senses))
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.getWordSenses(1) }
        }
    }

    // ---- B3.4 Sense（含 memory.md 要求的必有音标）----

    @Test
    fun `B3_4 词义 id 非正时抛出`() {
        val senses = WordSenses(word(), listOf(sense(id = 0)))
        val repository = WordBookRepository(FakeApi(senses = senses))
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.getWordSenses(1) }
        }
    }

    @Test
    fun `B3_4 词义释义空白时抛出`() {
        val senses = WordSenses(word(), listOf(sense(definition = "")))
        val repository = WordBookRepository(FakeApi(senses = senses))
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.getWordSenses(1) }
        }
    }

    @Test
    fun `B3_4 词义音标空白时抛出`() {
        val senses = WordSenses(word(), listOf(sense(phonetic = "  ")))
        val repository = WordBookRepository(FakeApi(senses = senses))
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.getWordSenses(1) }
        }
    }

    @Test
    fun `B3_4 书内条目携带的词义同样受校验`() {
        val contents = WordBookContents(book(), listOf(entry(senses = listOf(sense(phonetic = "")))))
        val repository = WordBookRepository(FakeApi(contents = contents))
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.getWordBookContents(1) }
        }
    }

    // ---- B3.5 合法响应原样返回 ----

    @Test
    fun `B3_5 合法单词书列表原样返回`() = runTest {
        val books = listOf(book(id = 1), book(id = 2, name = "六级核心"))
        val repository = WordBookRepository(FakeApi(books = books))
        assertEquals(books, repository.getWordBooks())
    }

    @Test
    fun `B3_5 合法书内内容原样返回同一实例`() = runTest {
        val contents = WordBookContents(book(), listOf(entry()))
        val repository = WordBookRepository(FakeApi(contents = contents))
        assertSame(contents, repository.getWordBookContents(1))
    }

    @Test
    fun `B3_5 合法词义响应原样返回同一实例`() = runTest {
        val senses = WordSenses(word(), listOf(sense(), sense(id = 2)))
        val repository = WordBookRepository(FakeApi(senses = senses))
        assertSame(senses, repository.getWordSenses(1))
    }

    @Test
    fun `B3_5 空单词书列表不抛出，交由 ViewModel 判空`() = runTest {
        val repository = WordBookRepository(FakeApi(books = emptyList()))
        assertEquals(emptyList<WordBook>(), repository.getWordBooks())
    }

    @Test
    fun `B3_5 书内条目为空不抛出`() = runTest {
        val contents = WordBookContents(book(), emptyList())
        val repository = WordBookRepository(FakeApi(contents = contents))
        assertSame(contents, repository.getWordBookContents(1))
    }
}
