/**
 * 验证单 Activity 导航图、参数传递、返回栈恢复与 Fragment 级 ViewModel 作用域。
 */
package com.kytech.mylinguo.wordbook

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kytech.mylinguo.R
import com.kytech.mylinguo.home.HomeFragment
import com.kytech.mylinguo.home.HomeFragmentDirections
import com.kytech.mylinguo.home.MainActivity
import com.kytech.mylinguo.wordbook.ui.pages.booklist.WordBookListFragment
import com.kytech.mylinguo.wordbook.ui.pages.booklist.WordBookListFragmentDirections
import com.kytech.mylinguo.wordbook.ui.pages.booklist.WordBookListViewModel
import com.kytech.mylinguo.wordbook.ui.pages.detail.WordDetailFragment
import com.kytech.mylinguo.wordbook.ui.pages.detail.WordDetailFragmentArgs
import com.kytech.mylinguo.wordbook.ui.pages.wordlist.WordListFragment
import com.kytech.mylinguo.wordbook.ui.pages.wordlist.WordListFragmentArgs
import com.kytech.mylinguo.wordbook.ui.pages.wordlist.WordListFragmentDirections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WordBookNavigationTest {

    private fun ActivityScenario<MainActivity>.withActivity(
        block: (MainActivity) -> Unit,
    ) = onActivity { activity ->
        activity.supportFragmentManager.executePendingTransactions()
        activity.navHost().childFragmentManager.executePendingTransactions()
        block(activity)
    }

    private fun MainActivity.navHost(): NavHostFragment =
        supportFragmentManager.findFragmentById(R.id.main_nav_host) as NavHostFragment

    private fun MainActivity.currentFragment(): Fragment =
        requireNotNull(navHost().childFragmentManager.primaryNavigationFragment)

    private fun MainActivity.openWordBooks() {
        navHost().navController.navigate(
            HomeFragmentDirections.actionHomeFragmentToWordBookListFragment(),
        )
    }

    private fun MainActivity.openWordList(bookId: Long = 42, bookName: String = "四级核心") {
        navHost().navController.navigate(
            WordBookListFragmentDirections.actionWordBookListFragmentToWordListFragment(
                wordBookId = bookId,
                wordBookName = bookName,
            ),
        )
    }

    private fun MainActivity.openWordDetail(wordId: Long = 7, wordText: String = "hello") {
        navHost().navController.navigate(
            WordListFragmentDirections.actionWordListFragmentToWordDetailFragment(
                wordId = wordId,
                wordText = wordText,
            ),
        )
    }

    @Test
    fun B5_1_清单只有MainActivity且它是唯一启动入口() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val packageManager = context.packageManager
        val launchers = packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setPackage(context.packageName),
            0,
        )
        assertEquals(1, launchers.size)
        assertEquals(MainActivity::class.java.name, launchers.single().activityInfo.name)

        @Suppress("DEPRECATION")
        val activities = packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_ACTIVITIES)
            .activities
            .orEmpty()
            .map { it.name }
            .filter { it.startsWith(context.packageName) }
        assertEquals(listOf(MainActivity::class.java.name), activities)
    }

    @Test
    fun B5_2_首次启动由导航图装载首页且重建不重复添加() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.withActivity { activity ->
                assertTrue(activity.currentFragment() is HomeFragment)
                assertEquals(R.id.homeFragment, activity.navHost().navController.currentDestination?.id)
            }

            scenario.recreate()

            scenario.withActivity { activity ->
                assertTrue(activity.currentFragment() is HomeFragment)
                assertEquals(1, activity.navHost().childFragmentManager.fragments.size)
            }
        }
    }

    @Test
    fun B5_3_导航图把书id与书名传给词表页() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.withActivity { it.openWordBooks() }
            scenario.withActivity { it.openWordList() }

            scenario.withActivity { activity ->
                val fragment = activity.currentFragment()
                assertTrue(fragment is WordListFragment)
                val args = WordListFragmentArgs.fromBundle(fragment.requireArguments())
                assertEquals(42L, args.wordBookId)
                assertEquals("四级核心", args.wordBookName)
                assertEquals(R.id.wordListFragment, activity.navHost().navController.currentDestination?.id)
            }
        }
    }

    @Test
    fun B5_4_导航图把单词id与文本传给详情页() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.withActivity { it.openWordBooks() }
            scenario.withActivity { it.openWordList() }
            scenario.withActivity { it.openWordDetail() }

            scenario.withActivity { activity ->
                val fragment = activity.currentFragment()
                assertTrue(fragment is WordDetailFragment)
                val args = WordDetailFragmentArgs.fromBundle(fragment.requireArguments())
                assertEquals(7L, args.wordId)
                assertEquals("hello", args.wordText)
            }
        }
    }

    @Test
    fun B5_5_系统返回由NavController逐级回到首页() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.withActivity { it.openWordBooks() }
            scenario.withActivity { it.openWordList() }
            scenario.withActivity { it.openWordDetail() }

            scenario.withActivity { it.onBackPressedDispatcher.onBackPressed() }
            scenario.withActivity { assertTrue(it.currentFragment() is WordListFragment) }

            scenario.withActivity { it.onBackPressedDispatcher.onBackPressed() }
            scenario.withActivity { assertTrue(it.currentFragment() is WordBookListFragment) }

            scenario.withActivity { it.onBackPressedDispatcher.onBackPressed() }
            scenario.withActivity { assertTrue(it.currentFragment() is HomeFragment) }
        }
    }

    @Test
    fun B5_5_重建后保留当前目的地和返回栈() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.withActivity { it.openWordBooks() }
            scenario.withActivity { it.openWordList() }
            scenario.recreate()

            scenario.withActivity { activity ->
                assertTrue(activity.currentFragment() is WordListFragment)
            }
            scenario.withActivity { it.onBackPressedDispatcher.onBackPressed() }
            scenario.withActivity { assertTrue(it.currentFragment() is WordBookListFragment) }
        }
    }

    @Test
    fun B5_8_ViewModel随目的地Fragment而非Activity作用域() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.withActivity { it.openWordBooks() }
            scenario.withActivity { activity ->
                val fragment = activity.currentFragment()
                assertNotSame(activity.viewModelStore, fragment.viewModelStore)
            }
        }
    }

    @Test
    fun B1_4_Activity重建后保留单词书列表ViewModel() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var before: WordBookListViewModel? = null
            var after: WordBookListViewModel? = null

            scenario.withActivity { it.openWordBooks() }
            scenario.withActivity { activity ->
                before = ViewModelProvider(activity.currentFragment())[WordBookListViewModel::class.java]
            }
            scenario.recreate()
            scenario.withActivity { activity ->
                after = ViewModelProvider(activity.currentFragment())[WordBookListViewModel::class.java]
            }

            assertSame(before, after)
        }
    }

    @Test
    fun B1_3_View销毁重建后保留单词书列表ViewModel() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var before: WordBookListViewModel? = null
            var after: WordBookListViewModel? = null

            scenario.withActivity { it.openWordBooks() }
            scenario.withActivity { activity ->
                before = ViewModelProvider(activity.currentFragment())[WordBookListViewModel::class.java]
            }
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.withActivity { activity ->
                after = ViewModelProvider(activity.currentFragment())[WordBookListViewModel::class.java]
            }

            assertSame(before, after)
        }
    }
}
