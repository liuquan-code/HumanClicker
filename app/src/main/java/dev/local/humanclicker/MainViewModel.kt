package dev.local.humanclicker

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.local.humanclicker.data.ProfileStore
import dev.local.humanclicker.domain.ClickProfile
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = application.repo()

    val store = repo.store.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ProfileStore(),
    )

    fun setOnboardingDone(done: Boolean) {
        viewModelScope.launch { repo.setOnboardingDone(done) }
    }

    fun setSelectedProfile(id: String?) {
        viewModelScope.launch { repo.setSelected(id) }
    }

    fun saveProfile(profile: ClickProfile) {
        viewModelScope.launch { repo.saveProfile(profile) }
    }

    fun deleteProfile(id: String) {
        viewModelScope.launch { repo.deleteProfile(id) }
    }

    fun setDoubleTapToStop(v: Boolean) {
        viewModelScope.launch { repo.setDoubleTapToStop(v) }
    }
}
