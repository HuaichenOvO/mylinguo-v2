package com.kytech.mylinguo.core.di

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.kytech.mylinguo.BuildConfig
import com.kytech.mylinguo.wordbook.data.WordBookApi
import com.kytech.mylinguo.wordbook.data.WordBookRepository
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * 应用级依赖容器。
 *
 * 当前为手写实现，后续替换为 Hilt Module（见 docs/memory/android-wordbook.md 的客户端主链路决策）。
 * 声明为接口，以便 instrumented 测试在启动 Activity 前替换为携带假数据的实现。
 */
interface AppContainer {
    val wordBookRepository: WordBookRepository
}

class DefaultAppContainer(
    private val baseUrl: String = BuildConfig.BASE_URL,
) : AppContainer {

    private val gson: Gson by lazy {
        GsonBuilder().create()
    }

    private val wordBookApi: WordBookApi by lazy {
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(WordBookApi::class.java)
    }

    override val wordBookRepository: WordBookRepository by lazy {
        WordBookRepository(wordBookApi)
    }
}
