package com.kytech.mylinguo.wordbook

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.kytech.mylinguo.BuildConfig
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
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

object WordBookGraph {
    val gson: Gson by lazy {
        GsonBuilder().create()
    }

    private val api: WordBookApi by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(WordBookApi::class.java)
    }

    val repository: WordBookRepository by lazy {
        WordBookRepository(api)
    }
}
