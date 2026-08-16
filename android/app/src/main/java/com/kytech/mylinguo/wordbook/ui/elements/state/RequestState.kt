package com.kytech.mylinguo.wordbook.ui.elements.state

sealed interface RequestState<out T> {
    data object Loading : RequestState<Nothing>

    data class Content<T>(val value: T) : RequestState<T>

    data class Empty(val message: String) : RequestState<Nothing>

    data class Error(val message: String) : RequestState<Nothing>
}
