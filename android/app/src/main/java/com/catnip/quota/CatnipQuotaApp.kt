package com.catnip.quota

import android.app.Application
import com.catnip.quota.data.QuotaRepository

class CatnipQuotaApp : Application() {
    lateinit var repository: QuotaRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = QuotaRepository(this)
    }
}
