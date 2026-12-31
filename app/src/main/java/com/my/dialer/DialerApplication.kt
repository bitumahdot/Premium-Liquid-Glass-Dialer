package com.my.dialer

import android.app.Application

class DialerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Keep initialization lightweight for instant cold start.
    }
}
