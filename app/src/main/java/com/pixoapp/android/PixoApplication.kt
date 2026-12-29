package com.pixoapp.android

import android.app.Application
import com.google.android.filament.Filament

class PixoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Filament.init()
    }
}
