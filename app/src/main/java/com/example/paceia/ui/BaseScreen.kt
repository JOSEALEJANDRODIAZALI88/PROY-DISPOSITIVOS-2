package com.example.paceia.ui

import android.content.Context
import android.view.View
import com.example.paceia.MainActivity

abstract class BaseScreen(val host: MainActivity) {
    val ctx: Context get() = host
    val root: View by lazy { build() }
    protected abstract fun build(): View
    open fun onShow() {}
    open fun onHide() {}
    open fun onDestroy() {}
}
