package pl.mankevich.dikotlininject.di

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

// On Kotlin/Native the public `Dispatchers.IO` is a top-level EXTENSION property in the
// `kotlinx.coroutines` package, not a member of the `Dispatchers` object — the member of the same
// name is `internal`, and members win resolution over extensions. Hence the explicit
// `import kotlinx.coroutines.IO`; without it this file does not compile
// ("Cannot access 'val IO': it is internal in 'kotlinx.coroutines.Dispatchers'").
// Semantics match the jvm/android actuals: the same IO dispatcher kotlinx-coroutines exposes for
// blocking work, mirroring di_dagger's `providesIODispatcher()`.
actual val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
