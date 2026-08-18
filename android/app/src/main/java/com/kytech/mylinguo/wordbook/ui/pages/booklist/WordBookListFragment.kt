package com.kytech.mylinguo.wordbook.ui.pages.booklist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.fragment.findNavController
import com.kytech.mylinguo.appContainer
import com.kytech.mylinguo.wordbook.ui.elements.fragment.BaseComposeFragment
import com.kytech.mylinguo.wordbook.ui.elements.viewmodel.SimpleViewModelFactory

class WordBookListFragment : BaseComposeFragment() {
    private val viewModel: WordBookListViewModel by viewModels {
        SimpleViewModelFactory {
            WordBookListViewModel(appContainer().wordBookRepository)
        }
    }

    @Composable
    override fun FragmentContent() {
        val state by viewModel.state.collectAsStateWithLifecycle()
        WordBookListScreen(
            state = state,
            onBookClick = { book ->
                findNavController().navigate(
                    WordBookListFragmentDirections
                        .actionWordBookListFragmentToWordListFragment(
                            wordBookId = book.id,
                            wordBookName = book.name,
                        ),
                )
            },
            onBack = ::navigateBack,
            onRetry = viewModel::retry,
        )
    }
}
