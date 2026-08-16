/**
 * 验证行为边界 B6.1-B6.7 与 B5.7：三个 Screen 在四种状态下的渲染契约。
 *
 * 三个 Screen 都是 state 入参的纯函数，不碰网络，可直接以 Compose 测试驱动。
 * 主题统一以 dynamicColor = false 固定，避免真机动态取色影响断言。
 */
package com.kytech.mylinguo.wordbook.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kytech.mylinguo.wordbook.ui.elements.state.RequestState
import com.kytech.mylinguo.core.theme.Mylinguov2Theme
import com.kytech.mylinguo.wordbook.data.Sense
import com.kytech.mylinguo.wordbook.data.Word
import com.kytech.mylinguo.wordbook.data.WordBook
import com.kytech.mylinguo.wordbook.data.WordBookContents
import com.kytech.mylinguo.wordbook.data.WordBookEntry
import com.kytech.mylinguo.wordbook.data.WordSenses
import com.kytech.mylinguo.wordbook.ui.pages.booklist.WordBookListScreen
import com.kytech.mylinguo.wordbook.ui.pages.detail.WordDetailScreen
import com.kytech.mylinguo.wordbook.ui.pages.wordlist.WordListScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WordBookScreensTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun show(content: @Composable () -> Unit) {
        composeRule.setContent {
            Mylinguov2Theme(dynamicColor = false) { content() }
        }
    }

    private fun word(id: Long = 1, text: String = "hello", language: String = "en") =
        Word(id = id, text = text, normalizedText = text, languageCode = language)

    private fun sense(
        id: Long = 1,
        definition: String = "你好",
        phonetic: String = "/həˈloʊ/",
        partOfSpeech: String? = "int.",
        example: String? = null,
    ) = Sense(
        id = id,
        definition = definition,
        phonetic = phonetic,
        partOfSpeech = partOfSpeech,
        example = example,
        position = 0,
        objectKeys = emptyList(),
    )

    private fun entry(
        entryId: Long = 1,
        learningDefinition: String = "打招呼用语",
        note: String? = null,
        word: Word = word(),
    ) = WordBookEntry(
        entryId = entryId,
        learningDefinition = learningDefinition,
        position = 0,
        note = note,
        word = word,
        senses = listOf(sense()),
    )

    private fun book(
        id: Long = 1,
        name: String = "四级核心",
        description: String? = "考纲词汇",
    ) = WordBook(id = id, name = name, description = description)

    // ---- B6.1 Loading ----

    @Test
    fun B6_1_加载态显示进度指示器() {
        show { WordBookListScreen(RequestState.Loading, {}, {}, {}) }

        composeRule
            .onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))
            .assertExists()
    }

    // ---- B6.2 Error / Empty ----

    @Test
    fun B6_2_错误态显示文案与重试按钮且可点击() {
        var retried = 0
        show { WordBookListScreen(RequestState.Error("网络坏了"), {}, {}, { retried++ }) }

        composeRule.onNodeWithText("网络坏了").assertIsDisplayed()
        composeRule.onNodeWithText("重试").assertIsDisplayed().performClick()

        assertEquals(1, retried)
    }

    @Test
    fun B6_2_空态显示文案但没有重试按钮() {
        show { WordBookListScreen(RequestState.Empty("还没有可用的单词书"), {}, {}, {}) }

        composeRule.onNodeWithText("还没有可用的单词书").assertIsDisplayed()
        composeRule.onNodeWithText("重试").assertDoesNotExist()
    }

    // ---- B6.3 书卡 ----

    @Test
    fun B6_3_书卡显示名称与描述并可点击() {
        var clicked: WordBook? = null
        val target = book(name = "六级核心", description = "进阶词汇")
        show { WordBookListScreen(RequestState.Content(listOf(target)), { clicked = it }, {}, {}) }

        composeRule.onNodeWithText("六级核心").assertIsDisplayed()
        composeRule.onNodeWithText("进阶词汇").assertIsDisplayed()
        composeRule.onNodeWithText("六级核心").performClick()

        assertEquals(target, clicked)
    }

    @Test
    fun B6_3_描述为null时回退暂无描述() {
        show { WordBookListScreen(RequestState.Content(listOf(book(description = null))), {}, {}, {}) }

        composeRule.onNodeWithText("暂无描述").assertIsDisplayed()
    }

    @Test
    fun B6_3_描述为空白时回退暂无描述() {
        show { WordBookListScreen(RequestState.Content(listOf(book(description = "   "))), {}, {}, {}) }

        composeRule.onNodeWithText("暂无描述").assertIsDisplayed()
    }

    // ---- B6.4 书内空态由 Screen 判断 ----

    @Test
    fun B6_4_书内条目为空显示专用文案() {
        val contents = WordBookContents(book(), emptyList())
        show { WordListScreen("四级核心", RequestState.Content(contents), {}, {}, {}) }

        composeRule.onNodeWithText("这本单词书暂时没有词语").assertIsDisplayed()
        composeRule.onNodeWithText("重试").assertDoesNotExist()
    }

    // ---- B6.5 词义空态由 Screen 判断 ----

    @Test
    fun B6_5_词义为空显示专用文案() {
        val senses = WordSenses(word(), emptyList())
        show { WordDetailScreen("hello", RequestState.Content(senses), {}, {}) }

        composeRule.onNodeWithText("这个单词暂时没有词义详情").assertIsDisplayed()
    }

    // ---- B6.6 条目卡 ----

    @Test
    fun B6_6_条目卡显示单词语言码与学习释义并可点击() {
        var clicked: Word? = null
        val target = word(text = "world", language = "en-US")
        val contents = WordBookContents(
            book(),
            listOf(entry(learningDefinition = "世界", word = target)),
        )
        show { WordListScreen("四级核心", RequestState.Content(contents), { clicked = it }, {}, {}) }

        composeRule.onNodeWithText("world").assertIsDisplayed()
        composeRule.onNodeWithText("en-US").assertIsDisplayed()
        composeRule.onNodeWithText("世界").assertIsDisplayed()
        composeRule.onNodeWithText("world").performClick()

        assertEquals(target, clicked)
    }

    @Test
    fun B6_6_备注非空白时带书内备注前缀() {
        val contents = WordBookContents(book(), listOf(entry(note = "易混词")))
        show { WordListScreen("四级核心", RequestState.Content(contents), {}, {}, {}) }

        composeRule.onNodeWithText("书内备注：易混词").assertIsDisplayed()
    }

    @Test
    fun B6_6_备注为空白时不渲染备注行() {
        val contents = WordBookContents(book(), listOf(entry(note = "  ")))
        show { WordListScreen("四级核心", RequestState.Content(contents), {}, {}, {}) }

        composeRule.onNodeWithText("书内备注：", substring = true).assertDoesNotExist()
    }

    // ---- B6.7 词义卡 ----

    @Test
    fun B6_7_词义卡显示词性音标与释义() {
        val senses = WordSenses(word(), listOf(sense(partOfSpeech = "n.", definition = "问候")))
        show { WordDetailScreen("hello", RequestState.Content(senses), {}, {}) }

        composeRule.onNodeWithText("n.").assertIsDisplayed()
        composeRule.onNodeWithText("/həˈloʊ/").assertIsDisplayed()
        composeRule.onNodeWithText("问候").assertIsDisplayed()
    }

    @Test
    fun B6_7_词性为null时回退词义() {
        val senses = WordSenses(word(), listOf(sense(partOfSpeech = null)))
        show { WordDetailScreen("hello", RequestState.Content(senses), {}, {}) }

        composeRule.onNodeWithText("词义").assertIsDisplayed()
    }

    @Test
    fun B6_7_例句非空白时渲染() {
        val senses = WordSenses(word(), listOf(sense(example = "Hello there!")))
        show { WordDetailScreen("hello", RequestState.Content(senses), {}, {}) }

        composeRule.onNodeWithText("Hello there!").assertIsDisplayed()
    }

    @Test
    fun B6_7_例句为空白时不渲染() {
        val senses = WordSenses(word(), listOf(sense(example = "   ")))
        show { WordDetailScreen("hello", RequestState.Content(senses), {}, {}) }

        composeRule.onNodeWithText("   ").assertDoesNotExist()
    }

    @Test
    fun B6_7_详情页顶部显示单词与语言码() {
        val senses = WordSenses(word(text = "brave", language = "en-GB"), listOf(sense()))
        show { WordDetailScreen("brave", RequestState.Content(senses), {}, {}) }

        composeRule.onNodeWithText("en-GB").assertIsDisplayed()
    }

    // ---- B5.7 数据到达前标题用传入名称 ----

    @Test
    fun B5_7_书内页加载态标题显示传入书名() {
        show { WordListScreen("四级核心", RequestState.Loading, {}, {}, {}) }

        composeRule.onNodeWithText("四级核心").assertIsDisplayed()
    }

    @Test
    fun B5_7_详情页加载态标题显示传入单词() {
        show { WordDetailScreen("serendipity", RequestState.Loading, {}, {}) }

        composeRule.onNodeWithText("serendipity").assertIsDisplayed()
    }

    @Test
    fun B5_7_书内页错误态仍保留传入书名标题() {
        show { WordListScreen("四级核心", RequestState.Error("网络坏了"), {}, {}, {}) }

        composeRule.onNodeWithText("四级核心").assertIsDisplayed()
        composeRule.onNodeWithText("网络坏了").assertIsDisplayed()
    }

    // ---- 返回按钮 ----

    @Test
    fun 返回按钮回调可触发() {
        var back = 0
        show { WordBookListScreen(RequestState.Loading, {}, { back++ }, {}) }

        composeRule.onNodeWithText("返回").performClick()

        assertEquals(1, back)
    }
}
