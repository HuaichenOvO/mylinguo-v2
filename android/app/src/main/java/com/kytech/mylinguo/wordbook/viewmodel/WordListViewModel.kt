package com.kytech.mylinguo.wordbook.viewmodel

import com.kytech.mylinguo.wordbook.WordBookContents
import com.kytech.mylinguo.wordbook.WordBookRepository

class WordListViewModel(
    repository: WordBookRepository,
    wordBookId: Long,
) : SingleRequestViewModel<WordBookContents>(
    request = { repository.getWordBookContents(wordBookId) },
    isEmpty = { false },
    emptyMessage = "",
)
