package com.kytech.mylinguo.wordbook.ui.pages.wordlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kytech.mylinguo.wordbook.ui.elements.component.MessagePane
import com.kytech.mylinguo.wordbook.ui.elements.component.PageScaffold
import com.kytech.mylinguo.wordbook.ui.elements.component.RequestContent
import com.kytech.mylinguo.wordbook.ui.elements.state.RequestState
import com.kytech.mylinguo.wordbook.data.Word
import com.kytech.mylinguo.wordbook.data.WordBookContents
import com.kytech.mylinguo.wordbook.data.WordBookEntry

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
