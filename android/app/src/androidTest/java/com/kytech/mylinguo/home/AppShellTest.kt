/**
 * 验证行为边界 B5.9 与 B5.10：首页外壳的自适应导航与 tab 切换行为。
 *
 * 本文件在展开宽度（平板）下执行，断言导航项呈侧向垂直堆叠；
 * 紧凑宽度分支需另建手机 AVD。
 */
package com.kytech.mylinguo.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppShellTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun B5_9_展开宽度下导航项垂直堆叠于左侧() {
        val root = rule.onRoot().getBoundsInRoot()
        val home = rule.onNodeWithText("Home").getBoundsInRoot()
        val profile = rule.onNodeWithText("Profile").getBoundsInRoot()

        // 侧向导航：Profile 位于 Home 下方（垂直堆叠），而非并排
        assertTrue(
            "期望垂直堆叠，实际 home=$home profile=$profile",
            profile.top > home.bottom,
        )
        // 且整体位于左半侧
        assertTrue(
            "期望位于左半侧，实际 home=$home root=$root",
            home.right.value < root.width.value / 2f,
        )
    }

    @Test
    fun B5_9_三个导航项都存在() {
        rule.onNodeWithText("Home").assertIsDisplayed()
        rule.onNodeWithText("Favorites").assertIsDisplayed()
        rule.onNodeWithText("Profile").assertIsDisplayed()
    }

    @Test
    fun B5_10_切换tab不改变内容区() {
        rule.onNodeWithText("打开单词书").assertIsDisplayed()

        rule.onNodeWithText("Favorites").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("打开单词书").assertIsDisplayed()

        rule.onNodeWithText("Profile").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("打开单词书").assertIsDisplayed()
    }
}
