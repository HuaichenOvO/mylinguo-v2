/**
 * 验证行为边界 B5.1-B5.5、B5.8 与 B1.3、B1.4：宿主 Activity 的导航与 ViewModel 保留。
 *
 * 导航直接由 WordBookActivity 的 openWordList / openWordDetail 驱动，
 * 「点击触发回调」那一半由 WordBookScreensTest 覆盖，两者合起来构成完整链路。
 */
package com.kytech.mylinguo.wordbook

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kytech.mylinguo.home.MainActivity
import com.kytech.mylinguo.wordbook.data.Word
import com.kytech.mylinguo.wordbook.data.WordBook
import com.kytech.mylinguo.wordbook.ui.pages.booklist.WordBookListFragment
import com.kytech.mylinguo.wordbook.ui.pages.booklist.WordBookListViewModel
import com.kytech.mylinguo.wordbook.ui.pages.detail.WordDetailFragment
import com.kytech.mylinguo.wordbook.ui.pages.wordlist.WordListFragment
import com.kytech.mylinguo.wordbook.ui.pages.wordlist.WordListViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WordBookNavigationTest {

    private val book = WordBook(id = 42, name = "四级核心", description = null)
    private val word = Word(id = 7, text = "hello", normalizedText = "hello", languageCode = "en")

    private fun ActivityScenario<WordBookActivity>.withActivity(
        block: (WordBookActivity) -> Unit,
    ) = onActivity { activity ->
        activity.supportFragmentManager.executePendingTransactions()
        block(activity)
    }

    private fun WordBookActivity.topFragment(): Fragment =
        supportFragmentManager.fragments.last()

    // ---- B5.1 清单配置 ----

    @Test
    fun B5_1_只有MainActivity是启动入口且单词书页不导出() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager

        val launchers = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setPackage(context.packageName),
            0,
        )
        assertEquals(1, launchers.size)
        assertEquals(MainActivity::class.java.name, launchers.first().activityInfo.name)

        val info = pm.getActivityInfo(
            ComponentName(context, WordBookActivity::class.java),
            0,
        )
        assertFalse(info.exported)
    }

    // ---- B5.2 首屏装载 ----

    @Test
    fun B5_2_首次进入装载单词书列表页() {
        ActivityScenario.launch(WordBookActivity::class.java).use { scenario ->
            scenario.withActivity { activity ->
                val fragments = activity.supportFragmentManager.fragments
                assertEquals(1, fragments.size)
                assertTrue(fragments.first() is WordBookListFragment)
            }
        }
    }

    @Test
    fun B5_2_重建后不重复添加列表页() {
        ActivityScenario.launch(WordBookActivity::class.java).use { scenario ->
            scenario.withActivity { }
            scenario.recreate()

            scenario.withActivity { activity ->
                val fragments = activity.supportFragmentManager.fragments
                assertEquals(1, fragments.size)
                assertTrue(fragments.first() is WordBookListFragment)
            }
        }
    }

    // ---- B5.3 打开词表页 ----

    @Test
    fun B5_3_打开词表页传入书id与书名并压入命名回退栈() {
        ActivityScenario.launch(WordBookActivity::class.java).use { scenario ->
            scenario.withActivity { it.openWordList(book) }

            scenario.withActivity { activity ->
                val fragment = activity.topFragment()
                assertTrue(fragment is WordListFragment)

                val args = fragment.requireArguments()
                assertEquals(42L, args.getLong("word_book_id"))
                assertEquals("四级核心", args.getString("word_book_name"))

                val manager = activity.supportFragmentManager
                assertEquals(1, manager.backStackEntryCount)
                assertEquals("word-book:42", manager.getBackStackEntryAt(0).name)
            }
        }
    }

    // ---- B5.4 打开详情页 ----

    @Test
    fun B5_4_打开详情页传入单词id与文本并压入命名回退栈() {
        ActivityScenario.launch(WordBookActivity::class.java).use { scenario ->
            scenario.withActivity { it.openWordDetail(word) }

            scenario.withActivity { activity ->
                val fragment = activity.topFragment()
                assertTrue(fragment is WordDetailFragment)

                val args = fragment.requireArguments()
                assertEquals(7L, args.getLong("word_id"))
                assertEquals("hello", args.getString("word_text"))

                val manager = activity.supportFragmentManager
                assertEquals("word:7", manager.getBackStackEntryAt(0).name)
            }
        }
    }

    // ---- B5.5 返回逐级出栈 ----

    @Test
    fun B5_5_返回逐级出栈() {
        ActivityScenario.launch(WordBookActivity::class.java).use { scenario ->
            scenario.withActivity { it.openWordList(book) }
            scenario.withActivity { it.openWordDetail(word) }
            scenario.withActivity { activity ->
                assertEquals(2, activity.supportFragmentManager.backStackEntryCount)
            }

            scenario.withActivity { it.onBackPressedDispatcher.onBackPressed() }
            scenario.withActivity { activity ->
                assertEquals(1, activity.supportFragmentManager.backStackEntryCount)
                assertTrue(activity.topFragment() is WordListFragment)
            }

            scenario.withActivity { it.onBackPressedDispatcher.onBackPressed() }
            scenario.withActivity { activity ->
                assertEquals(0, activity.supportFragmentManager.backStackEntryCount)
                assertTrue(activity.topFragment() is WordBookListFragment)
            }
        }
    }

    /**
     * 根页返回不得被 FragmentManager 消费。
     *
     * 此处不断言 Activity 被 finish：Android 12 起根 Activity 的返回改为将任务移至后台
     * 而非 finish，是平台行为，不属于本应用契约。
     */
    @Test
    fun B5_5_列表根页返回不做页内出栈() {
        ActivityScenario.launch(WordBookActivity::class.java).use { scenario ->
            scenario.withActivity { activity ->
                assertEquals(0, activity.supportFragmentManager.backStackEntryCount)
                assertTrue(activity.isTaskRoot)
            }

            scenario.withActivity { it.onBackPressedDispatcher.onBackPressed() }

            scenario.withActivity { activity ->
                assertEquals(0, activity.supportFragmentManager.backStackEntryCount)
                assertTrue(activity.topFragment() is WordBookListFragment)
            }
        }
    }

    // ---- B5.8 各页面 ViewModel 相互独立 ----

    @Test
    fun B5_8_不同书的词表页持有不同ViewModel实例() {
        ActivityScenario.launch(WordBookActivity::class.java).use { scenario ->
            var first: WordListViewModel? = null
            var second: WordListViewModel? = null

            scenario.withActivity { it.openWordList(book) }
            scenario.withActivity { activity ->
                first = ViewModelProvider(activity.topFragment())[WordListViewModel::class.java]
            }

            scenario.withActivity { it.openWordList(book.copy(id = 99, name = "六级核心")) }
            scenario.withActivity { activity ->
                second = ViewModelProvider(activity.topFragment())[WordListViewModel::class.java]
            }

            assertNotSame(first, second)
        }
    }

    @Test
    fun B5_8_ViewModel随Fragment而非Activity作用域() {
        ActivityScenario.launch(WordBookActivity::class.java).use { scenario ->
            scenario.withActivity { activity ->
                val fragment = activity.topFragment()
                assertNotSame(activity.viewModelStore, fragment.viewModelStore)
            }
        }
    }

    // ---- B1.3 / B1.4 ViewModel 保留（等价于「不重新请求」，因请求只在 init 触发）----

    @Test
    fun B1_4_重建后保留同一ViewModel实例() {
        ActivityScenario.launch(WordBookActivity::class.java).use { scenario ->
            var before: WordBookListViewModel? = null
            var after: WordBookListViewModel? = null

            scenario.withActivity { activity ->
                before = ViewModelProvider(
                    activity.topFragment(),
                )[WordBookListViewModel::class.java]
            }

            scenario.recreate()

            scenario.withActivity { activity ->
                after = ViewModelProvider(
                    activity.topFragment(),
                )[WordBookListViewModel::class.java]
            }

            assertSame(before, after)
        }
    }

    @Test
    fun B1_3_View销毁重建后保留同一ViewModel实例() {
        ActivityScenario.launch(WordBookActivity::class.java).use { scenario ->
            var before: WordBookListViewModel? = null
            var after: WordBookListViewModel? = null

            scenario.withActivity { activity ->
                before = ViewModelProvider(
                    activity.topFragment(),
                )[WordBookListViewModel::class.java]
            }

            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)

            scenario.withActivity { activity ->
                after = ViewModelProvider(
                    activity.topFragment(),
                )[WordBookListViewModel::class.java]
            }

            assertSame(before, after)
        }
    }
}
