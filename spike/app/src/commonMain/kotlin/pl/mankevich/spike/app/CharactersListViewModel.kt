package pl.mankevich.spike.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.mankevich.spike.network.data.CharactersRepository
import pl.mankevich.spike.network.model.Character

data class CharactersListState(
    val isLoading: Boolean = false,
    val characters: List<Character> = emptyList(),
    val error: String? = null,
    val query: String = "",
)

/**
 * Multiplatform `androidx.lifecycle.ViewModel` (the JetBrains lifecycle artifact, works on
 * desktop/ios). DI-agnostic: a plain constructor — none of the legacy `@AssistedInject`/`@Assisted`.
 * (The real ViewModel uses Paging; that's deferred — this spike de-risks the toolchain, not paging.)
 */
class CharactersListViewModel(
    private val repository: CharactersRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(CharactersListState())
    val state: StateFlow<CharactersListState> = _state.asStateFlow()

    init {
        load()
    }

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query) }
        load(query)
    }

    fun load(name: String = _state.value.query) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            runCatching { repository.getCharacters(name) }
                .onSuccess { characters -> _state.update { it.copy(isLoading = false, characters = characters) } }
                .onFailure { e -> _state.update { it.copy(isLoading = false, error = e.message ?: "Unknown error") } }
        }
    }
}
