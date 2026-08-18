package com.kytech.mylinguo.wordbook.ui.pages.wordlist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.kytech.mylinguo.appContainer
import com.kytech.mylinguo.wordbook.ui.elements.fragment.BaseComposeFragment
import com.kytech.mylinguo.wordbook.ui.elements.viewmodel.SimpleViewModelFactory

class WordListFragment : BaseComposeFragment() {
    private val args: WordListFragmentArgs by navArgs()

    private val wordBookId: Long
        get() = args.wordBookId

    private val wordBookName: String
        get() = args.wordBookName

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
            onWordClick = { word ->
                findNavController().navigate(
                    WordListFragmentDirections.actionWordListFragmentToWordDetailFragment(
                        wordId = word.id,
                        wordText = word.text,
                    ),
                )
            },
            onBack = ::navigateBack,
            onRetry = viewModel::retry,
        )
    }
}
