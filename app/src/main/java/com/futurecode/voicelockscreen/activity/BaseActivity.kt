package com.futurecode.voicelockscreen.activity

import android.content.Context
import android.graphics.Color
import androidx.appcompat.app.AppCompatActivity
import android.os.Build
import androidx.core.view.WindowCompat

open class BaseActivity : AppCompatActivity() {

    @Suppress("DEPRECATION")
    protected fun configureBrandedSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) window.isStatusBarContrastEnforced = false
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)


    }
}