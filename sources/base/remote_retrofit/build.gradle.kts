import extensions.applyChucker

plugins {
    id("scripts.android-module-convention")
    id("scripts.dagger-convention")
}

dependencies {
    applyChucker()

    implementation(libs.retrofit.core)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.retrofit.converter.scalars)
    implementation(libs.okhttp.logging.interceptor)

    api(project(":remote_api"))
    implementation(project(":core"))

    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
}