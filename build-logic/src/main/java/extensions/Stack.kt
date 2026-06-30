package extensions

import org.gradle.api.Project

/** `-Pstack=kmp` selects the multiplatform stack; anything else (or absent) = legacy Android. */
val Project.isKmpStack: Boolean
    get() = providers.gradleProperty("stack").orNull?.lowercase() == "kmp"

/** Module names that exist only in one stack, so the other stack must not configure them. */
val LEGACY_ONLY_MODULES = setOf("remote_retrofit", "di_dagger")
val KMP_ONLY_MODULES = setOf("remote_ktorfit", "di_kotlininject")
