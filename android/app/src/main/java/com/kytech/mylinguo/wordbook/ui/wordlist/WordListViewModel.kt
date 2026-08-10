package com.kytech.mylinguo.wordbook.ui.wordlist

import com.kytech.mylinguo.core.ui.viewmodel.SingleRequestViewModel
import com.kytech.mylinguo.wordbook.data.WordBookContents
import com.kytech.mylinguo.wordbook.data.WordBookRepository

class WordListViewModel(
    repository: WordBookRepository,
    wordBookId: Long,
) : SingleRequestViewModel<WordBookContents>(
    request = { repository.getWordBookContents(wordBookId) },
    isEmpty = { false },
    emptyMessage = "",
)
