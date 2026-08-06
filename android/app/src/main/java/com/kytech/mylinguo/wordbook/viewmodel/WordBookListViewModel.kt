package com.kytech.mylinguo.wordbook.viewmodel

import com.kytech.mylinguo.wordbook.WordBook
import com.kytech.mylinguo.wordbook.WordBookRepository

class WordBookListViewModel(repository: WordBookRepository) :
    SingleRequestViewModel<List<WordBook>>(
        request = repository::getWordBooks,
        isEmpty = List<WordBook>::isEmpty,
        emptyMessage = "还没有可用的单词书",
    )
