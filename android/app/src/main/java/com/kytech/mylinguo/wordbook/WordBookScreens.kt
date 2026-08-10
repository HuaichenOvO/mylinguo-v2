package com.kytech.mylinguo.wordbook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kytech.mylinguo.wordbook.viewmodel.RequestState
import com.kytech.mylinguo.wordbook.data.Sense
import com.kytech.mylinguo.wordbook.data.Word
import com.kytech.mylinguo.wordbook.data.WordBook
import com.kytech.mylinguo.wordbook.data.WordBookContents
import com.kytech.mylinguo.wordbook.data.WordBookEntry
import com.kytech.mylinguo.wordbook.data.WordSenses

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
internal fun WordListScreen(
    requestedBookName: String,
    state: RequestState<WordBookContents>,
    onWordClick: (Word) -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    PageScaffold(title = requestedBookName, onBack = onBack) { contentPadding ->
        RequestContent(
            state = state,
            onRetry = onRetry,
            modifier = Modifier.padding(contentPadding),
        ) { contents ->
            if (contents.entries.isEmpty()) {
                MessagePane(message = "这本单词书暂时没有词语")
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(contents.entries, key = WordBookEntry::entryId) { entry ->
                        WordEntryCard(entry = entry, onClick = { onWordClick(entry.word) })
                    }
                }
            }
        }
    }
}

@Composable
internal fun WordDetailScreen(
    requestedWord: String,
    state: RequestState<WordSenses>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    PageScaffold(title = requestedWord, onBack = onBack) { contentPadding ->
        RequestContent(
            state = state,
            onRetry = onRetry,
            modifier = Modifier.padding(contentPadding),
        ) { response ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        text = response.word.text,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = response.word.languageCode,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (response.senses.isEmpty()) {
                    item { Text("这个单词暂时没有词义详情") }
                } else {
                    items(response.senses, key = Sense::id) { sense ->
                        SenseCard(sense)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PageScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("返回")
                    }
                },
            )
        },
        content = content,
    )
}

@Composable
private fun <T> RequestContent(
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

@Composable
private fun MessagePane(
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

@Composable
private fun WordEntryCard(
    entry: WordBookEntry,
    onClick: () -> Unit,
) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = entry.word.text,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = entry.word.languageCode,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = entry.learningDefinition,
                style = MaterialTheme.typography.bodyMedium,
            )
            entry.note?.takeIf(String::isNotBlank)?.let { note ->
                Text(
                    text = "书内备注：$note",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SenseCard(sense: Sense) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = sense.partOfSpeech ?: "词义",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(text = sense.phonetic, style = MaterialTheme.typography.bodyMedium)
            }
            Text(text = sense.definition, style = MaterialTheme.typography.bodyLarge)
            sense.example?.takeIf(String::isNotBlank)?.let { example ->
                Text(
                    text = example,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
