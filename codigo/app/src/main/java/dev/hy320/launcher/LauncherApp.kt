package dev.hy320.launcher

import android.app.Application

/** Ponto de partida do processo (launcher ou filtro): liga o guarda do filtro e reaplica os ajustes de imagem. */
class LauncherApp : Application() {
    override fun onCreate() {
        super.onCreate()
        FilterGuard.start(this)
        Picture.restore(this)
    }
}
