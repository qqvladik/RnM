package pl.mankevich.dikotlininject.di

// The platform handle the graph needs to build Room. android wraps Context; desktop/iOS need nothing
// (the file path is derived from the OS in the database-builder actual). This is the ADR 007 §4
// "PlatformProvider" seam, minimised to what 07d actually consumes.
expect class PlatformContext
