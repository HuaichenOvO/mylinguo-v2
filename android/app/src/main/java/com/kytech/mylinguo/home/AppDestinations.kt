package com.kytech.mylinguo.home

import androidx.annotation.StringRes
import com.kytech.mylinguo.R

/**
 * 首页外壳的四个导航目标。
 */
enum class AppDestinations(
    @param:StringRes val label: Int,
    val icon: Int,
) {
    HOME(R.string.navigation_home, R.drawable.ic_home),
    EXPLORE(R.string.navigation_explore, R.drawable.ic_explore),
    WORD_STUDY(R.string.navigation_word_study, R.drawable.ic_word_book),
    ME(R.string.navigation_me, R.drawable.ic_me),
}
