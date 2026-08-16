package com.kytech.mylinguo

import android.app.Application
import androidx.fragment.app.Fragment
import com.kytech.mylinguo.core.di.AppContainer
import com.kytech.mylinguo.core.di.DefaultAppContainer

/**
 * 承载应用级依赖容器。
 *
 * 除了提供注入缝，它也为后续接入 Room 与 OkHttp 缓存预留了 Context —— 那两者都需要
 * Application Context，原先无 Context 的单例形态届时必须重写。
 */
class MylinguoApplication : Application() {
    /** 声明为 var，以便 instrumented 测试在启动 Activity 前替换为假容器。 */
    var container: AppContainer = DefaultAppContainer()
}

internal fun Fragment.appContainer(): AppContainer =
    (requireActivity().application as? MylinguoApplication)?.container
        ?: error("Application 必须是 MylinguoApplication：${requireActivity().application.javaClass.name}")
