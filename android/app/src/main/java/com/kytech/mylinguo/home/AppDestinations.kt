package com.kytech.mylinguo.home

import androidx.annotation.StringRes
import com.kytech.mylinguo.R

/**
 * 首页外壳的三个导航目标。
 */
enum class AppDestinations(
    @param:StringRes val label: Int,
    val icon: Int,
) {
    HOME(R.string.navigation_home, R.drawable.ic_home),
    WORD_STUDY(R.string.navigation_word_study, R.drawable.ic_favorite),
    PROFILE(R.string.navigation_profile, R.drawable.ic_account_box),
}
