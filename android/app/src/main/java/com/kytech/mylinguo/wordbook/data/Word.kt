package com.kytech.mylinguo.wordbook.data

import com.google.gson.annotations.SerializedName

data class Word(
    @SerializedName("id") val id: Long,
    @SerializedName("text") val text: String,
    @SerializedName("normalized_text") val normalizedText: String,
    @SerializedName("language_code") val languageCode: String,
)

data class WordSenses(
    @SerializedName("word") val word: Word,
    @SerializedName("senses") val senses: List<Sense>,
)
