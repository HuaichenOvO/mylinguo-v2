package com.kytech.mylinguo.wordbook.ui.pages.wordlist

import com.kytech.mylinguo.wordbook.ui.elements.viewmodel.SingleRequestViewModel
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
