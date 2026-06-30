package pl.mankevich.dikotlininject.di

import me.tatarka.inject.annotations.Scope

// Single scope for the whole kmp graph (spike finding #2: no child component may repeat a scope —
// avoided here by using ONE component, so one scope is correct and sufficient).
@Scope
annotation class AppScope
