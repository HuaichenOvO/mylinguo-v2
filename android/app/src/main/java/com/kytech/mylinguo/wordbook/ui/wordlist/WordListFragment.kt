package com.kytech.mylinguo.wordbook.ui.wordlist

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kytech.mylinguo.appContainer
import com.kytech.mylinguo.core.ui.fragment.BaseComposeFragment
import com.kytech.mylinguo.core.ui.viewmodel.SimpleViewModelFactory
import com.kytech.mylinguo.wordbook.WordBookNavigator
import com.kytech.mylinguo.wordbook.ui.wordlist.WordListScreen
import com.kytech.mylinguo.wordbook.ui.wordlist.WordListViewModel
import com.kytech.mylinguo.wordbook.wordBookNavigator

class WordListFragment : BaseComposeFragment() {
    private val navigator: WordBookNavigator
        get() = wordBookNavigator()

    private val wordBookId: Long
        get() = requireArguments().getLong(ARG_WORD_BOOK_ID)

    private val wordBookName: String
        get() = requireArguments().getString(ARG_WORD_BOOK_NAME).orEmpty()

    private val viewModel: WordListViewModel by viewModels {
        SimpleViewModelFactory {
            WordListViewModel(
                repository = appContainer().wordBookRepository,
                wordBookId = wordBookId,
            )
        }
    }

    @Composable
    override fun FragmentContent() {
        val state by viewModel.state.collectAsStateWithLifecycle()
        WordListScreen(
            requestedBookName = wordBookName,
            state = state,
            onWordClick = navigator::openWordDetail,
            onBack = ::navigateBack,
            onRetry = viewModel::retry,
        )
    }

    companion object {
        private const val ARG_WORD_BOOK_ID = "word_book_id"
        private const val ARG_WORD_BOOK_NAME = "word_book_name"

        fun newInstance(wordBookId: Long, wordBookName: String) =
            WordListFragment().apply {
                arguments = Bundle().apply {
                    putLong(ARG_WORD_BOOK_ID, wordBookId)
                    putString(ARG_WORD_BOOK_NAME, wordBookName)
                }
            }
    }
}
