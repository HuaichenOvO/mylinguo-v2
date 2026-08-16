package com.kytech.mylinguo.wordbook.ui.elements.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kytech.mylinguo.wordbook.ui.elements.state.RequestState

/**
 * 把 RequestState 的四态渲染统一到一处：
 * Loading 显示进度指示器，Empty 只显示文案，Error 额外提供重试入口，Content 交给调用方。
 */
@Composable
internal fun <T> RequestContent(
    state: RequestState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        when (state) {
            RequestState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            is RequestState.Empty -> MessagePane(message = state.message)
            is RequestState.Error -> MessagePane(
                message = state.message,
                actionLabel = "重试",
                onAction = onRetry,
            )

            is RequestState.Content -> content(state.value)
        }
    }
}

/**
 * 居中的单段提示，可选带一个操作按钮。
 */
@Composable
internal fun MessagePane(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = message, style = MaterialTheme.typography.bodyLarge)
        if (actionLabel != null && onAction != null) {
            Button(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}
