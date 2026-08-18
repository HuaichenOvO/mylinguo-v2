/**
 * 验证唯一 MainActivity 中从首页进入单词书并逐级点击、传参和返回的完整链路。
 */
package com.kytech.mylinguo.wordbook

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kytech.mylinguo.MylinguoApplication
import com.kytech.mylinguo.R
import com.kytech.mylinguo.core.di.AppContainer
import com.kytech.mylinguo.home.MainActivity
import com.kytech.mylinguo.wordbook.data.Sense
import com.kytech.mylinguo.wordbook.data.Word
import com.kytech.mylinguo.wordbook.data.WordBook
import com.kytech.mylinguo.wordbook.data.WordBookApi
import com.kytech.mylinguo.wordbook.data.WordBookContents
import com.kytech.mylinguo.wordbook.data.WordBookEntry
import com.kytech.mylinguo.wordbook.data.WordBookRepository
import com.kytech.mylinguo.wordbook.data.WordSenses
import com.kytech.mylinguo.wordbook.ui.pages.detail.WordDetailFragment
import com.kytech.mylinguo.wordbook.ui.pages.detail.WordDetailFragmentArgs
import com.kytech.mylinguo.wordbook.ui.pages.wordlist.WordListFragment
import com.kytech.mylinguo.wordbook.ui.pages.wordlist.WordListFragmentArgs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement

@RunWith(AndroidJUnit4::class)
class WordBookEndToEndNavigationTest {

    private val book = WordBook(id = 42, name = "四级核心", description = "考纲词汇")
    private val word = Word(7, "serendipity", "serendipity", "en")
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

    private inner class FakeApi : WordBookApi {
        override suspend fun getWordBooks() = listOf(book)
        override suspend fun getWordBookContents(wordBookId: Long) =
            WordBookContents(wordBook = book, entries = listOf(entry))

        override suspend fun getWordSenses(wordId: Long) =
            WordSenses(word = word, senses = listOf(sense))
    }

    private val composeRule = createAndroidComposeRule<MainActivity>()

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

    private fun navHost() =
        composeRule.activity.supportFragmentManager
            .findFragmentById(R.id.main_nav_host) as NavHostFragment

    private fun currentFragment() =
        requireNotNull(navHost().childFragmentManager.primaryNavigationFragment)

    private fun openWordBooks() {
        rule.onNodeWithText("打开单词书").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("四级核心").assertExists()
    }

    @Test
    fun B5_3_从首页点击书卡进入词表页并带上参数() {
        openWordBooks()
        rule.onNodeWithText("考纲词汇").assertExists()
        rule.onNodeWithText("四级核心").performClick()
        rule.waitForIdle()

        val fragment = currentFragment()
        assertTrue("期望抵达词表页，实际 $fragment", fragment is WordListFragment)
        val args = WordListFragmentArgs.fromBundle(fragment.requireArguments())
        assertEquals(42L, args.wordBookId)
        assertEquals("四级核心", args.wordBookName)
    }

    @Test
    fun B5_4_点击词条进入详情页并带上参数() {
        openWordBooks()
        rule.onNodeWithText("四级核心").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("serendipity").performClick()
        rule.waitForIdle()

        val fragment = currentFragment()
        assertTrue("期望抵达详情页，实际 $fragment", fragment is WordDetailFragment)
        val args = WordDetailFragmentArgs.fromBundle(fragment.requireArguments())
        assertEquals(7L, args.wordId)
        assertEquals("serendipity", args.wordText)
    }

    @Test
    fun B5_5_从详情页逐级返回到首页() {
        openWordBooks()
        rule.onNodeWithText("四级核心").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("serendipity").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("返回").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("四级核心").assertExists()

        rule.onNodeWithText("返回").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("四级核心").assertExists()

        rule.onNodeWithText("返回").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("打开单词书").assertExists()
    }
}
