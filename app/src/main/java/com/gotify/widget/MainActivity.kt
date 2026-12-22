package com.gotify.widget

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.gotify.widget.databinding.ActivityMainBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        loadSavedSettings()

        binding.btnSaveAndSync.setOnClickListener {
            saveAndTestConnection()
        }

        binding.btnOpenServer.setOnClickListener {
            val url = binding.inputServerUrl.text?.toString()?.trim()?.trimEnd('/').orEmpty()
            if (url.isNotEmpty()) {
                runCatching {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            } else {
                showStatus("Enter a Gotify server URL first.", isError = true)
            }
        }
    }

    private fun loadSavedSettings() {
        binding.inputServerUrl.setText(GotifyPrefs.getServerUrl(this))
        binding.inputClientToken.setText(GotifyPrefs.getClientToken(this))
        binding.inputMessageLimit.setText(GotifyPrefs.getMessageLimit(this).toString())
        binding.inputRefreshMinutes.setText(GotifyPrefs.getRefreshMinutes(this).toString())

        val cachedCount = GotifyPrefs.getCachedMessages(this).size
        val error = GotifyPrefs.getLastError(this)
        when {
            error.isNotBlank() -> showStatus("Last sync error: $error", isError = true)
            cachedCount > 0 -> showStatus("Cached $cachedCount notifications ready for widget.", isError = false)
            else -> binding.statusCard.visibility = View.GONE
        }
    }

    private fun saveAndTestConnection() {
        val url = binding.inputServerUrl.text?.toString()?.trim()?.trimEnd('/').orEmpty()
        val token = binding.inputClientToken.text?.toString()?.trim().orEmpty()
        val limit = binding.inputMessageLimit.text?.toString()?.toIntOrNull() ?: 25
        val refreshMinutes = binding.inputRefreshMinutes.text?.toString()?.toLongOrNull() ?: 1L

        if (url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) {
            showStatus("Server URL must start with http:// or https://", isError = true)
            return
        }
        if (token.isBlank()) {
            showStatus("Client token is required (Gotify → Clients → Create).", isError = true)
            return
        }

        GotifyPrefs.saveConfig(this, url, token, limit, refreshMinutes)
        GotifyWebSocketService.start(this)
        GotifySyncWorker.schedulePeriodic(this, refreshMinutes)

        binding.btnSaveAndSync.isEnabled = false
        showStatus("Connecting to Gotify…", isError = false)

        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                GotifyApiClient.fetchMessages(url, token, limit.coerceIn(5, 100))
            }
            binding.btnSaveAndSync.isEnabled = true

            when (result) {
                is FetchResult.Success -> {
                    GotifyPrefs.saveMessages(this@MainActivity, result.messages)
                    GotifyWidgetProvider.refreshAllWidgets(this@MainActivity)
                    showStatus(
                        "Saved! Synced ${result.messages.size} notifications. Add the widget from your home screen.",
                        isError = false
                    )
                }
                is FetchResult.Error -> {
                    GotifyPrefs.saveLastError(this@MainActivity, result.reason)
                    GotifyWidgetProvider.refreshAllWidgets(this@MainActivity)
                    showStatus("Saved, but sync failed: ${result.reason}", isError = true)
                }
            }
        }
    }

    private fun showStatus(message: String, isError: Boolean) {
        binding.statusCard.visibility = View.VISIBLE
        binding.statusText.text = message
        val bgRes = if (isError) R.color.status_error_bg else R.color.status_ok_bg
        val fgRes = if (isError) R.color.status_error_fg else R.color.status_ok_fg
        binding.statusCard.setCardBackgroundColor(getColor(bgRes))
        binding.statusText.setTextColor(getColor(fgRes))
    }
}
