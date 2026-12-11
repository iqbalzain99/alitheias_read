package com.miz.alitheiasread.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.data.SearchCache
import com.miz.alitheiasread.network.OpenLibraryDoc
import com.miz.alitheiasread.ui.theme.Spacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SearchViewModel(private val repo: BookRepository) : ViewModel() {
    var query by mutableStateOf("")
        private set

    private val _results = MutableStateFlow<List<OpenLibraryDoc>>(emptyList())
    val results = _results.asStateFlow()

    private val _searching = MutableStateFlow(false)
    val searching = _searching.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val _addedKeys = MutableStateFlow<Set<String>>(emptySet())
    val addedKeys = _addedKeys.asStateFlow()

    private var job: Job? = null

    init {
        // Leaving the Search tab destroys this VM; restore the last query and hits
        // from the session cache so coming back costs no request.
        SearchCache.last()?.let { (cachedQuery, cachedResults) ->
            query = cachedQuery
            _results.value = cachedResults
        }
    }

    fun onQueryChange(value: String) {
        query = value
        job?.cancel()
        if (value.isBlank()) {
            _results.value = emptyList()
            _searching.value = false
            return
        }
        job = viewModelScope.launch {
            delay(400)
            _searching.value = true
            _error.value = null
            try {
                val results = repo.search(value)
                _results.value = results
                SearchCache.rememberLast(value, results)
                _searching.value = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _results.value = emptyList()
                _error.value = "Couldn't reach Open Library. Check your connection."
                _searching.value = false
            }
        }
    }

    fun add(doc: OpenLibraryDoc) {
        viewModelScope.launch {
            repo.add(repo.toLibraryBook(doc))
            _addedKeys.update { it + doc.key }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(repository: BookRepository) {
    val vm: SearchViewModel = viewModel { SearchViewModel(repository) }
    val results by vm.results.collectAsStateWithLifecycle()
    val searching by vm.searching.collectAsStateWithLifecycle()
    val addedKeys by vm.addedKeys.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search", style = MaterialTheme.typography.headlineMedium) }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TextField(
                value = vm.query,
                onValueChange = vm::onQueryChange,
                placeholder = { Text("Search Open Library") },
                leadingIcon = {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                shape = MaterialTheme.shapes.large,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.screen, vertical = Spacing.card)
            )
            when {
                searching -> CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(Spacing.card)
                )

                error != null -> Text(
                    error.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = Spacing.screen)
                )

                vm.query.isBlank() -> Text(
                    "Search Open Library",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.screen)
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = Spacing.screen,
                    end = Spacing.screen,
                    top = Spacing.gap,
                    bottom = Spacing.screen
                ),
                verticalArrangement = Arrangement.spacedBy(Spacing.gap)
            ) {
                if (!searching && error == null && results.isEmpty() && vm.query.isNotBlank()) {
                    item {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = Spacing.section),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("No results", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Try another title, author, or ISBN.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                items(results, key = { it.key }) { doc ->
                    SearchResultRow(
                        doc = doc,
                        added = doc.key in addedKeys,
                        onAdd = { vm.add(doc) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    doc: OpenLibraryDoc,
    added: Boolean,
    onAdd: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.card),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (doc.coverUrl != null) {
                AsyncImage(
                    model = doc.coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
            } else {
                Box(
                    Modifier
                        .size(56.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = Spacing.card)
            ) {
                Text(
                    doc.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    doc.author,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                doc.editionLine?.let {
                    Text(
                        it,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (added) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = Spacing.gap)
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        "Added",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = Spacing.gap)
                    )
                }
            } else {
                FilledTonalButton(onClick = onAdd) { Text("Add") }
            }
        }
    }
}
