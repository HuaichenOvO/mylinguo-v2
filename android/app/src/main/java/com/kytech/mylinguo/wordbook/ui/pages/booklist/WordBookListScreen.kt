package com.kytech.mylinguo.wordbook.ui.pages.booklist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kytech.mylinguo.wordbook.ui.elements.component.PageScaffold
import com.kytech.mylinguo.wordbook.ui.elements.component.RequestContent
import com.kytech.mylinguo.wordbook.ui.elements.state.RequestState
import com.kytech.mylinguo.wordbook.data.WordBook

@Composable
internal fun WordBookListScreen(
    state: RequestState<List<WordBook>>,
    onBookClick: (WordBook) -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    PageScaffold(title = "单词书", onBack = onBack) { contentPadding ->
        RequestContent(
            state = state,
            onRetry = onRetry,
            modifier = Modifier.padding(contentPadding),
        ) { books ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(books, key = WordBook::id) { book ->
                    WordBookCard(book = book, onClick = { onBookClick(book) })
                }
            }
        }
    }
}

@Composable
private fun WordBookCard(
    book: WordBook,
    onClick: () -> Unit,
) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = book.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = book.description?.takeIf(String::isNotBlank) ?: "暂无描述",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
