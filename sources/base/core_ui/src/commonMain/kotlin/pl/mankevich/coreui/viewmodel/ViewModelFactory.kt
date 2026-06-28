package pl.mankevich.coreui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlin.reflect.KClass

interface ViewModelFactory {

    fun <VM : ViewModel> create(modelClass: KClass<VM>, handle: SavedStateHandle): VM
}
