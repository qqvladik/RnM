package pl.mankevich.coreui.mvi

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class MviViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private data class CountState(val count: Int)
    private object Increment

    // Minimal MviViewModel: each intent emits one Transform that increments the count.
    private class CounterViewModel : MviViewModel<Any, StateWithEffects<CountState, Nothing>>(
        StateWithEffects(CountState(0))
    ) {
        override fun executeIntent(intent: Any): Flow<Transform<StateWithEffects<CountState, Nothing>>> =
            flowOf(
                object : Transform<StateWithEffects<CountState, Nothing>> {
                    override fun reduce(current: StateWithEffects<CountState, Nothing>) =
                        current.copy(state = current.state.copy(count = current.state.count + 1))
                }
            )
    }

    @Test
    fun intentReducesStateOnDesktop() = runTest(dispatcher) {
        val viewModel = CounterViewModel()
        // Subscribe so the lazy stateWithEffects starts (onSubscription → initialize → scan).
        val job = launch { viewModel.stateWithEffects.collect {} }
        advanceUntilIdle()
        assertEquals(0, viewModel.stateWithEffects.value.state.count)

        viewModel.sendIntent(Increment)
        advanceUntilIdle()
        assertEquals(1, viewModel.stateWithEffects.value.state.count)

        viewModel.sendIntent(Increment)
        advanceUntilIdle()
        assertEquals(2, viewModel.stateWithEffects.value.state.count)

        job.cancel()
    }
}
