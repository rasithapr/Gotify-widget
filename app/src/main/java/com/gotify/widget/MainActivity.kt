        val refreshMinutes = binding.inputRefreshMinutes.text?.toString()?.toLongOrNull() ?: 15L

        GotifyPrefs.saveConfig(this, url, token, limit, refreshMinutes)
        GotifyWebSocketService.start(this)
        GotifySyncWorker.schedulePeriodic(this, refreshMinutes)
        GotifySyncWorker.enqueueImmediate(this)
