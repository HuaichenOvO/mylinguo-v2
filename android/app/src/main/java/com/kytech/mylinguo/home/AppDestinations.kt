package com.kytech.mylinguo.home

import com.kytech.mylinguo.R

/**
 * 首页外壳的三个导航目标。
 */
enum class AppDestinations(
    val label: String,
    val icon: Int,
) {
    HOME("Home", R.drawable.ic_home),
    FAVORITES("Favorites", R.drawable.ic_favorite),
    PROFILE("Profile", R.drawable.ic_account_box),
}
