/**
 * 验证行为边界 B6.9：边到边下内容不被系统栏遮挡。
 *
 * 必须使用真实开启 enableEdgeToEdge 的 MainActivity，并进入单词书目的地；
 * 断言与真实系统栏 inset 比较，而非仅判断 top > 0 ——
 * TopAppBar 自身带内边距，只判 top > 0 在去掉 safeDrawingPadding 后仍会通过（已实测）。
 */
package com.kytech.mylinguo.wordbook

import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kytech.mylinguo.home.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WordBookInsetsTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun systemBarTopDp(): Float {
        var dp = 0f
        rule.activityRule.scenario.onActivity { activity ->
            val insets = ViewCompat.getRootWindowInsets(activity.window.decorView)
            val topPx = insets?.getInsets(WindowInsetsCompat.Type.systemBars())?.top ?: 0
            dp = topPx / activity.resources.displayMetrics.density
        }
        return dp
    }

    @Test
    fun B6_9_顶栏被系统栏内边距下推() {
        rule.onNodeWithText("打开单词书").performClick()
        rule.waitForIdle()

        val inset = systemBarTopDp()
        assertTrue(
            "系统栏 inset 为 0，当前环境不具备判定条件，本条断言无效",
            inset > 0f,
        )

        val back = rule.onNodeWithText("返回").getBoundsInRoot()
        assertTrue(
            "期望顶栏落在系统栏之下：back.top=${back.top.value}dp，systemBar=${inset}dp",
            back.top.value >= inset,
        )
    }
}
