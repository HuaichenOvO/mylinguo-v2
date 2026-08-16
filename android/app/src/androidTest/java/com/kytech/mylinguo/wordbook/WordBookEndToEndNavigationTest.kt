/**
 * 验证行为边界 B5.3、B5.4 的完整链路：真实点击卡片 → 抵达下一页且参数正确。
 *
 * 借助 MylinguoApplication.container 的注入缝塞入假数据，因此不依赖后端可达。
 * 与 WordBookNavigationTest 的区别：那里直接调用 openWordX 只验证导航契约，
 * 这里从用户点击出发，把「点击 → 回调 → 事务 → 参数」整条链路串起来。
 */
package com.kytech.mylinguo.wordbook

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kytech.mylinguo.MylinguoApplication
import com.kytech.mylinguo.core.di.AppContainer
import com.kytech.mylinguo.wordbook.data.Sense
import com.kytech.mylinguo.wordbook.data.Word
import com.kytech.mylinguo.wordbook.data.WordBook
import com.kytech.mylinguo.wordbook.data.WordBookApi
import com.kytech.mylinguo.wordbook.data.WordBookContents
import com.kytech.mylinguo.wordbook.data.WordBookEntry
import com.kytech.mylinguo.wordbook.data.WordBookRepository
import com.kytech.mylinguo.wordbook.data.WordSenses
import com.kytech.mylinguo.wordbook.ui.pages.detail.WordDetailFragment
import com.kytech.mylinguo.wordbook.ui.pages.wordlist.WordListFragment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WordBookEndToEndNavigationTest {

    private val book = WordBook(id = 42, name = "四级核心", description = "考纲词汇")

    private val word = Word(
        id = 7,
        text = "serendipity",
        normalizedText = "serendipity",
        languageCode = "en",
    )

    private val sense = Sense(
        id = 3,
        definition = "机缘巧合",
        phonetic = "/ˌserənˈdɪpəti/",
        partOfSpeech = "n.",
        example = null,
        position = 0,
        objectKeys = emptyList(),
    )

    private val entry = WordBookEntry(
        entryId = 11,
        learningDefinition = "意外发现珍奇事物的运气",
        position = 0,
        note = null,
        word = word,
        senses = listOf(sense),
    )

    /** 只返回预置数据，不触碰网络。 */
    private inner class FakeApi : WordBookApi {
        override suspend fun getWordBooks() = listOf(book)
        override suspend fun getWordBookContents(wordBookId: Long) =
            WordBookContents(wordBook = book, entries = listOf(entry))

        override suspend fun getWordSenses(wordId: Long) =
            WordSenses(word = word, senses = listOf(sense))
    }

    private val composeRule = createAndroidComposeRule<WordBookActivity>()

    /**
     * 假容器必须在 Activity 启动前装好。
     *
     * createAndroidComposeRule 会在 @Before 之前就启动 Activity，若在 @Before 里替换容器，
     * 最先执行的用例仍会用到真实容器（实测表现为「只有第一个用例失败」）。
     * 因此用 RuleChain 把安装排到 Activity 规则之外层。
     */
    @get:Rule
    val chain: RuleChain = RuleChain
        .outerRule(
            TestRule { base, _ ->
                object : Statement() {
                    override fun evaluate() {
                        val application =
                            ApplicationProvider.getApplicationContext<MylinguoApplication>()
                        val original = application.container
                        application.container = object : AppContainer {
                            override val wordBookRepository = WordBookRepository(FakeApi())
                        }
                        try {
                            base.evaluate()
                        } finally {
                            application.container = original
                        }
                    }
                }
            },
        )
        .around(composeRule)

    private val rule get() = composeRule

    private fun currentFragment() =
        composeRule.activity.supportFragmentManager.fragments.last()

    @Test
    fun B5_3_点击书卡进入词表页并带上书id与书名() {
        rule.onNodeWithText("四级核心").assertExists()

        rule.onNodeWithText("四级核心").performClick()
        rule.waitForIdle()

        val fragment = currentFragment()
        assertTrue("期望抵达词表页，实际 $fragment", fragment is WordListFragment)

        val args = fragment.requireArguments()
        assertEquals(42L, args.getLong("word_book_id"))
        assertEquals("四级核心", args.getString("word_book_name"))

        val manager = composeRule.activity.supportFragmentManager
        assertEquals("word-book:42", manager.getBackStackEntryAt(0).name)
    }

    @Test
    fun B5_4_点击词条进入详情页并带上单词id与文本() {
        rule.onNodeWithText("四级核心").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("serendipity").assertExists()

        rule.onNodeWithText("serendipity").performClick()
        rule.waitForIdle()

        val fragment = currentFragment()
        assertTrue("期望抵达详情页，实际 $fragment", fragment is WordDetailFragment)

        val args = fragment.requireArguments()
        assertEquals(7L, args.getLong("word_id"))
        assertEquals("serendipity", args.getString("word_text"))

        val manager = composeRule.activity.supportFragmentManager
        assertEquals("word:7", manager.getBackStackEntryAt(1).name)
    }

    @Test
    fun B5_3_书卡渲染的是容器提供的数据() {
        rule.onNodeWithText("四级核心").assertExists()
        rule.onNodeWithText("考纲词汇").assertExists()
    }

    @Test
    fun B5_5_从详情页逐级返回可回到列表根页() {
        rule.onNodeWithText("四级核心").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("serendipity").performClick()
        rule.waitForIdle()
        assertEquals(2, composeRule.activity.supportFragmentManager.backStackEntryCount)

        rule.onNodeWithText("返回").performClick()
        rule.waitForIdle()
        assertEquals(1, composeRule.activity.supportFragmentManager.backStackEntryCount)

        rule.onNodeWithText("返回").performClick()
        rule.waitForIdle()
        assertEquals(0, composeRule.activity.supportFragmentManager.backStackEntryCount)
        rule.onNodeWithText("四级核心").assertExists()
    }
}
