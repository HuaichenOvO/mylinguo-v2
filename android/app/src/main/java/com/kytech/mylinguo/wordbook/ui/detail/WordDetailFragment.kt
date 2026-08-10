package com.kytech.mylinguo.wordbook.ui.detail

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kytech.mylinguo.appContainer
import com.kytech.mylinguo.core.ui.fragment.BaseComposeFragment
import com.kytech.mylinguo.core.ui.viewmodel.SimpleViewModelFactory
import com.kytech.mylinguo.wordbook.ui.detail.WordDetailScreen
import com.kytech.mylinguo.wordbook.ui.detail.WordDetailViewModel

class WordDetailFragment : BaseComposeFragment() {
    private val wordId: Long
        get() = requireArguments().getLong(ARG_WORD_ID)

    private val wordText: String
        get() = requireArguments().getString(ARG_WORD_TEXT).orEmpty()

    private val viewModel: WordDetailViewModel by viewModels {
        SimpleViewModelFactory {
            WordDetailViewModel(
                repository = appContainer().wordBookRepository,
                wordId = wordId,
            )
        }
    }

    @Composable
    override fun FragmentContent() {
        val state by viewModel.state.collectAsStateWithLifecycle()
        WordDetailScreen(
            requestedWord = wordText,
            state = state,
            onBack = ::navigateBack,
            onRetry = viewModel::retry,
        )
    }

    companion object {
        private const val ARG_WORD_ID = "word_id"
        private const val ARG_WORD_TEXT = "word_text"

        fun newInstance(wordId: Long, wordText: String) =
            WordDetailFragment().apply {
                arguments = Bundle().apply {
                    putLong(ARG_WORD_ID, wordId)
                    putString(ARG_WORD_TEXT, wordText)
                }
            }
    }
}
