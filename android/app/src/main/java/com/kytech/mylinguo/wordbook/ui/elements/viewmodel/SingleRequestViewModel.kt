package com.kytech.mylinguo.wordbook.ui.elements.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kytech.mylinguo.wordbook.ui.elements.state.RequestState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 只发一次请求的 ViewModel 基类。
 *
 * 首次创建时发起一次请求，之后只有 retry() 才会再发；请求在途时重复 retry 被忽略。
 * 详见行为边界 B1.1-B1.7。
 */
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
