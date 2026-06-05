package com.example.youtubeauto

import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator

class CustomCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator {
        // Allow all hosts (including desktop head unit, standard Google systems, and aftermarket units)
        // for seamless personal/controlled testing.
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }

    override fun onCreateSession(): Session {
        return CustomCarAppSession()
    }
}
