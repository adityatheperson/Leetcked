package com.leetcked.app

import android.app.Application
import com.leetcked.app.di.AppContainer

class LeetckedApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
