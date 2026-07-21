package pl.mankevich.rnm

import android.app.Application
import android.content.Context
import pl.mankevich.dependencies.DependenciesProvider
import pl.mankevich.didagger.AppComponent

/**
 * Legacy (Dagger) stack seam. Builds the [AppComponent] graph and performs the member injection into
 * the [Application] that the legacy stack has always done in `MainApp.onCreate`.
 *
 * The `applicationContext` of an [Application] is the [Application] instance itself, so the cast is
 * safe — this is the only call site of this function and [MainApp] always passes `applicationContext`.
 */
fun createDependenciesProvider(context: Context): DependenciesProvider =
    AppComponent.init(context).also { appComponent ->
        appComponent.inject(context as Application)
    }
