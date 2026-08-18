/**
 * 验证行为边界 B5.9 与 B5.10：首页外壳的自适应导航与 tab 切换行为。
 *
 * 根据执行设备的实际窗口宽度，分别断言展开宽度下的侧向导航和紧凑宽度下的底部导航。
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
    fun B5_9_导航项布局匹配当前窗口宽度() {
        val root = rule.onRoot().getBoundsInRoot()
        val home = rule.onNodeWithText("Home").getBoundsInRoot()
        val profile = rule.onNodeWithText("Profile").getBoundsInRoot()

        if (root.width.value >= 600f) {
            assertTrue(
                "展开宽度下期望垂直堆叠，实际 home=$home profile=$profile",
                profile.top > home.bottom,
            )
            assertTrue(
                "展开宽度下期望位于左半侧，实际 home=$home root=$root",
                home.right.value < root.width.value / 2f,
            )
        } else {
            assertTrue(
                "紧凑宽度下期望水平排列，实际 home=$home profile=$profile",
                profile.left > home.right,
            )
            assertTrue(
                "紧凑宽度下期望位于屏幕底部，实际 home=$home root=$root",
                home.top.value > root.bottom.value / 2f,
            )
        }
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
