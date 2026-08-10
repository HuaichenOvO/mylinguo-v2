package com.kytech.mylinguo.wordbook

import androidx.fragment.app.Fragment
import com.kytech.mylinguo.wordbook.data.Word
import com.kytech.mylinguo.wordbook.data.WordBook

/**
 * 单词书主链路的导航能力。
 *
 * 由宿主 Activity 实现，使 Fragment 无需认识任何具体 Activity 类型。
 */
interface WordBookNavigator {
    fun openWordList(book: WordBook)

    fun openWordDetail(word: Word)
}

/**
 * 取当前宿主的导航器。宿主未实现时给出明确错误，而非 ClassCastException。
 */
internal fun Fragment.wordBookNavigator(): WordBookNavigator =
    requireActivity() as? WordBookNavigator
        ?: error("宿主 Activity 必须实现 WordBookNavigator：${requireActivity().javaClass.name}")
