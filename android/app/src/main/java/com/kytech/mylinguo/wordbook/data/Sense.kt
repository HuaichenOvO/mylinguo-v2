package com.kytech.mylinguo.wordbook.data

import com.google.gson.annotations.SerializedName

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
