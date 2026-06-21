package pl.mankevich.spike.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pl.mankevich.spike.network.model.Character

@Composable
fun App(appComponent: AppComponent) {
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            // ViewModel obtained from the active DI stack, scoped by the multiplatform viewModel{}.
            val viewModel: CharactersListViewModel =
                viewModel { appComponent.charactersListViewModel }
            val state by viewModel.state.collectAsStateWithLifecycle()

            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Text(
                    text = "Rick & Morty — KMP spike",
                    style = MaterialTheme.typography.titleLarge,
                )
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::onQueryChange,
                    label = { Text("Filter by name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                )

                when {
                    state.isLoading && state.characters.isEmpty() ->
                        Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }

                    state.error != null ->
                        Box(Modifier.fillMaxSize(), Alignment.Center) {
                            Text("Error: ${state.error}")
                        }

                    else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.characters) { character -> CharacterRow(character) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CharacterRow(character: Character) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(character.name, style = MaterialTheme.typography.titleMedium)
            Text(
                "${character.species} • ${character.status} • ${character.gender}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text("Origin: ${character.origin.name}", style = MaterialTheme.typography.bodySmall)
        }
    }
}
