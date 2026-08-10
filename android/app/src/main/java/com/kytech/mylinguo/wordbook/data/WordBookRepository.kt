package com.kytech.mylinguo.wordbook.data

class WordBookRepository(
    private val api: WordBookApi,
) {
    suspend fun getWordBooks(): List<WordBook> =
        api.getWordBooks().also { books ->
            books.forEach(::validateWordBook)
        }

    suspend fun getWordBookContents(wordBookId: Long): WordBookContents =
        api.getWordBookContents(wordBookId).also { contents ->
            validateWordBook(contents.wordBook)
            contents.entries.forEach(::validateEntry)
        }

    suspend fun getWordSenses(wordId: Long): WordSenses =
        api.getWordSenses(wordId).also { response ->
            validateWord(response.word)
            response.senses.forEach(::validateSense)
        }

    private fun validateWordBook(book: WordBook) {
        require(book.id > 0 && book.name.isNotBlank()) {
            "单词书响应缺少合法的 id 或 name"
        }
    }

    private fun validateEntry(entry: WordBookEntry) {
        require(entry.entryId > 0 && entry.learningDefinition.isNotBlank()) {
            "书内单词响应缺少合法的 entry_id 或 learning_definition"
        }
        validateWord(entry.word)
        entry.senses.forEach(::validateSense)
    }

    private fun validateWord(word: Word) {
        require(word.id > 0 && word.text.isNotBlank()) {
            "单词响应缺少合法的 id 或 text"
        }
    }

    private fun validateSense(sense: Sense) {
        require(sense.id > 0 && sense.definition.isNotBlank() && sense.phonetic.isNotBlank()) {
            "词义响应缺少合法的 id、definition 或 phonetic"
        }
    }
}
