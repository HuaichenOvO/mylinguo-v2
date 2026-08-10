package com.kytech.mylinguo.wordbook.fragment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kytech.mylinguo.wordbook.WordBookGraph
import com.kytech.mylinguo.wordbook.WordBookListScreen
import com.kytech.mylinguo.wordbook.WordBookNavigator
import com.kytech.mylinguo.wordbook.viewmodel.SimpleViewModelFactory
import com.kytech.mylinguo.wordbook.viewmodel.WordBookListViewModel
import com.kytech.mylinguo.wordbook.wordBookNavigator

class WordBookListFragment : BaseComposeFragment() {
    private val navigator: WordBookNavigator
        get() = wordBookNavigator()

    private val viewModel: WordBookListViewModel by viewModels {
        SimpleViewModelFactory {
            WordBookListViewModel(WordBookGraph.repository)
        }
    }

    @Composable
    override fun FragmentContent() {
        val state by viewModel.state.collectAsStateWithLifecycle()
        WordBookListScreen(
            state = state,
            onBookClick = navigator::openWordList,
            onBack = ::navigateBack,
            onRetry = viewModel::retry,
        )
    }
}
