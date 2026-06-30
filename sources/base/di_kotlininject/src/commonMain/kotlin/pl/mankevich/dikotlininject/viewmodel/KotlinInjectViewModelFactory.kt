package pl.mankevich.dikotlininject.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.ViewModelFactory
import kotlin.reflect.KClass

// kmp counterpart of di_dagger's DaggerViewModelFactory. The map is naturally KClass-keyed
// (kotlin-inject supports KClass map keys), so lookup is direct — no .java conversion (07b).
class KotlinInjectViewModelFactory(
    private val assistedFactories: Map<KClass<out ViewModel>, ViewModelAssistedFactory<out ViewModel>>,
) : ViewModelFactory {

    @Suppress("UNCHECKED_CAST")
    override fun <VM : ViewModel> create(modelClass: KClass<VM>, handle: SavedStateHandle): VM {
        val factory = assistedFactories[modelClass]
            ?: throw IllegalArgumentException("Unknown model class $modelClass")
        return factory.create(handle) as VM
    }
}
