package com.f7manager

import android.app.Application
import com.f7manager.data.AppDatabase
import com.f7manager.data.F7Repository

class F7App : Application() {
    val repository: F7Repository by lazy { F7Repository(AppDatabase.build(this), this) }
}
