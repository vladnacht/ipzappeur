package io.github.vladnacht.ipzappeur

import android.app.Application

/** Hand-rolled singletons: the app is too small for a dependency-injection framework. */
class AppGraph(private val app: Application)
