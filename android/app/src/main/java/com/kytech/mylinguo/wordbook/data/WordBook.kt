package com.kytech.mylinguo.wordbook.data

import com.google.gson.annotations.SerializedName

data class WordBook(
    @SerializedName("id") val id: Long,
    @SerializedName("name") val name: String,
    @SerializedName("description") val description: String?,
)

data class WordBookEntry(
    @SerializedName("entry_id") val entryId: Long,
    @SerializedName("learning_definition") val learningDefinition: String,
    @SerializedName("position") val position: Int,
    @SerializedName("note") val note: String?,
    @SerializedName("word") val word: Word,
    @SerializedName("senses") val senses: List<Sense>,
)

data class WordBookContents(
    @SerializedName("word_book") val wordBook: WordBook,
    @SerializedName("entries") val entries: List<WordBookEntry>,
)
