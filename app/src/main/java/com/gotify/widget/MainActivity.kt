package com.gotify.widget

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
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

        loadExistingConfig()

        binding.btnSaveAndSync.setOnClickListener {
            saveAndTestConnection()
        }

        binding.btnOpenServer.setOnClickListener {
            val url = binding.inputServerUrl.text?.toString().orEmpty().trim()
                .ifBlank { GotifyPrefs.getServerUrl(this) }
            if (url.startsWith("http://") || url.startsWith("https://")) {
                runCatching {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }.onFailure {
                    Toast.makeText(this, "Could not open browser.", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(this, "Enter a valid server URL first.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun loadExistingConfig() {
        binding.inputServerUrl.setText(GotifyPrefs.getServerUrl(this))
        binding.inputClientToken.setText(GotifyPrefs.getClientToken(this))
        binding.inputMessageLimit.setText(GotifyPrefs.getMessageLimit(this).toString())
        binding.inputRefreshMinutes.setText(GotifyPrefs.getRefreshMinutes(this).toString())
    }

    private fun saveAndTestConnection() {
        val url = binding.inputServerUrl.text?.toString().orEmpty().trim()
        val token = binding.inputClientToken.text?.toString().orEmpty().trim()
        val limit = binding.inputMessageLimit.text?.toString()?.toIntOrNull() ?: 25
        val refreshMinutes = binding.inputRefreshMinutes.text?.toString()?.toLongOrNull() ?: 15L

        if (url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) {
            showStatus("Enter a valid http:// or https:// Gotify URL.")
            return
        }
        if (token.isBlank()) {
            showStatus("Enter a valid Gotify client token.")
            return
        }

        GotifyPrefs.saveConfig(this, url, token, limit, refreshMinutes)
        GotifyWebSocketService.start(this)
        GotifySyncWorker.schedulePeriodic(this, refreshMinutes)

        binding.btnSaveAndSync.isEnabled = false
        showStatus("Testing connection to $url...")

        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                GotifyApiClient.fetchMessages(url, token, limit)
            }
            binding.btnSaveAndSync.isEnabled = true

            when (result) {
                is FetchResult.Success -> {
                    GotifyPrefs.saveMessages(this@MainActivity, result.messages)
                    GotifyWidgetProvider.refreshAllWidgets(this@MainActivity)
                    showStatus("Connected! Loaded ${result.messages.size} notifications and updated widget.")
                }
                is FetchResult.Error -> {
                    GotifyPrefs.saveLastError(this@MainActivity, result.reason)
                    GotifyWidgetProvider.refreshAllWidgets(this@MainActivity)
                    showStatus("Connection failed: ${result.reason}")
                }
            }
        }
    }

    private fun showStatus(message: String) {
        binding.statusCard.visibility = View.VISIBLE
        binding.statusText.text = message
    }
}
