package com.kytech.mylinguo.wordbook.ui.pages.detail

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kytech.mylinguo.wordbook.ui.elements.component.PageScaffold
import com.kytech.mylinguo.wordbook.ui.elements.component.RequestContent
import com.kytech.mylinguo.wordbook.ui.elements.state.RequestState
import com.kytech.mylinguo.wordbook.data.Sense
import com.kytech.mylinguo.wordbook.data.WordSenses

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
