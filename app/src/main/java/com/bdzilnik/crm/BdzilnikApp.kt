package com.bdzilnik.crm

import android.app.Application
import com.bdzilnik.crm.data.cloud.CloudRepository
import com.bdzilnik.crm.data.local.AppDatabase
import com.bdzilnik.crm.data.local.InitialData
import com.bdzilnik.crm.data.remote.NovaPoshtaRepository
import com.bdzilnik.crm.data.repo.OrderRepository
import com.bdzilnik.crm.data.repo.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Простий ручний DI-контейнер на рівні застосунку. */
class BdzilnikApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Перший запуск: наповнюємо порожню базу початковими даними.
        container.appScope.launch {
            InitialData.populateIfEmpty(container.db)
        }
    }
}

class AppContainer(app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val db: AppDatabase = AppDatabase.create(app)
    val novaPoshta = NovaPoshtaRepository()
    val orders = OrderRepository(db, novaPoshta)
    val cloud = CloudRepository(db)
    val settings = SettingsStore(app)
}
