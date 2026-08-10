package com.kytech.mylinguo.wordbook.data

import retrofit2.http.GET
import retrofit2.http.Path

interface WordBookApi {
    @GET("api/word-books")
    suspend fun getWordBooks(): List<WordBook>

    @GET("api/word-books/{wordBookId}/words")
    suspend fun getWordBookContents(
        @Path("wordBookId") wordBookId: Long,
    ): WordBookContents

    @GET("api/words/{wordId}/senses")
    suspend fun getWordSenses(
        @Path("wordId") wordId: Long,
    ): WordSenses
}
