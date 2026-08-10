package com.kytech.mylinguo.wordbook.viewmodel

import com.kytech.mylinguo.wordbook.data.WordBookRepository
import com.kytech.mylinguo.wordbook.data.WordSenses

class WordDetailViewModel(
    repository: WordBookRepository,
    wordId: Long,
) : SingleRequestViewModel<WordSenses>(
    request = { repository.getWordSenses(wordId) },
    isEmpty = { false },
    emptyMessage = "",
)
