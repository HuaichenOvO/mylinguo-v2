package com.kytech.mylinguo.wordbook

import com.google.gson.annotations.SerializedName

data class WordBook(
    @SerializedName("id") val id: Long,
    @SerializedName("name") val name: String,
    @SerializedName("description") val description: String?,
)

data class Word(
    @SerializedName("id") val id: Long,
    @SerializedName("text") val text: String,
    @SerializedName("normalized_text") val normalizedText: String,
    @SerializedName("language_code") val languageCode: String,
)

data class Sense(
    @SerializedName("id") val id: Long,
    @SerializedName("definition") val definition: String,
    @SerializedName("phonetic") val phonetic: String,
    @SerializedName("part_of_speech") val partOfSpeech: String?,
    @SerializedName("example") val example: String?,
    @SerializedName("position") val position: Int,
    @SerializedName("object_keys") val objectKeys: List<SenseObjectKey>,
)

data class SenseObjectKey(
    @SerializedName("id") val id: Long,
    @SerializedName("object_key") val objectKey: String,
    @SerializedName("object_type") val objectType: String,
    @SerializedName("mime_type") val mimeType: String?,
    @SerializedName("position") val position: Int,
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

data class WordSenses(
    @SerializedName("word") val word: Word,
    @SerializedName("senses") val senses: List<Sense>,
)
