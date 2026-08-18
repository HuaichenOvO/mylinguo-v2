package com.kytech.mylinguo.wordbook.ui.pages.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.fragment.navArgs
import com.kytech.mylinguo.appContainer
import com.kytech.mylinguo.wordbook.ui.elements.fragment.BaseComposeFragment
import com.kytech.mylinguo.wordbook.ui.elements.viewmodel.SimpleViewModelFactory

class WordDetailFragment : BaseComposeFragment() {
    private val args: WordDetailFragmentArgs by navArgs()

    private val wordId: Long
        get() = args.wordId

    private val wordText: String
        get() = args.wordText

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
}
