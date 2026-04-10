package dev.local.humanclicker

import android.app.Application
import dev.local.humanclicker.data.ProfileRepository

class HumanClickerApp : Application() {
    lateinit var repository: ProfileRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = ProfileRepository(this)
    }
}

fun Application.repo(): ProfileRepository = (this as HumanClickerApp).repository
