package com.kytech.mylinguo.wordbook.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonParseException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException

abstract class SingleRequestViewModel<T>(
    private val request: suspend () -> T,
    private val isEmpty: (T) -> Boolean,
    private val emptyMessage: String,
) : ViewModel() {
    private val mutableState = MutableStateFlow<RequestState<T>>(RequestState.Loading)
    val state: StateFlow<RequestState<T>> = mutableState.asStateFlow()

    private var requestJob: Job? = null

    init {
        executeRequest()
    }

    fun retry() {
        executeRequest()
    }

    private fun executeRequest() {
        if (requestJob?.isActive == true) return

        mutableState.value = RequestState.Loading
        requestJob = viewModelScope.launch {
            mutableState.value = try {
                val result = request()
                if (isEmpty(result)) {
                    RequestState.Empty(emptyMessage)
                } else {
                    RequestState.Content(result)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                RequestState.Error(exception.toReadableMessage())
            }
        }
    }
}

internal fun Exception.toReadableMessage(): String = when (this) {
    is UnknownHostException,
    is ConnectException,
    -> "无法连接服务器，请检查网络和服务地址"

    is SocketTimeoutException -> "请求超时，请稍后重试"
    is JsonParseException,
    is IllegalArgumentException,
    -> "服务器返回的数据格式不符合预期"

    is HttpException -> when (code()) {
        404 -> "请求的内容不存在或已被删除"
        in 500..599 -> "服务器暂时不可用，请稍后重试"
        else -> "请求失败（HTTP ${code()}）"
    }

    else -> "加载失败，请稍后重试"
}
