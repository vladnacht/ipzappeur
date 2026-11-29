package io.github.vladnacht.ipzappeur

import android.app.Application

class App : Application() {
    val graph: AppGraph by lazy { AppGraph(this) }
}
