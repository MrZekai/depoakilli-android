package com.bangiapps.aicleaner.lab

import android.app.Application

/** The Play builds have no Test Lab: nothing is recorded and nothing is drawn. */
@Suppress("UNUSED_PARAMETER")
object TestLab {
    fun install(app: Application) = Unit

    fun screen(name: String) = Unit

    fun event(text: String) = Unit
}
