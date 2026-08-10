package com.kytech.mylinguo.wordbook.ui.booklist

import com.kytech.mylinguo.core.ui.viewmodel.SingleRequestViewModel
import com.kytech.mylinguo.wordbook.data.WordBook
import com.kytech.mylinguo.wordbook.data.WordBookRepository

class WordBookListViewModel(repository: WordBookRepository) :
    SingleRequestViewModel<List<WordBook>>(
        request = repository::getWordBooks,
        isEmpty = List<WordBook>::isEmpty,
        emptyMessage = "还没有可用的单词书",
    )
