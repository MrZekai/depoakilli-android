package com.bangiapps.aicleaner.lab

import android.app.Application

/**
 * Test builds only (source set "lab"; the Play builds compile "nolab").
 * Records what the tester does and how the app keeps up, on this phone only.
 * It leaves the phone when the tester sends the report.
 */
object TestLab {
    internal var recorder: Recorder? = null
        private set

    fun install(app: Application) {
        if (recorder == null) recorder = Recorder(app).also(Recorder::start)
    }

    /** The page the user is on now. */
    fun screen(name: String) {
        recorder?.screen(name)
    }

    /** Something the app did (a scan ended, a cleanup started). */
    fun event(text: String) {
        recorder?.event(text)
    }
}
