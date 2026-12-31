package com.zex.sevenbrowser

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.ValueCallback
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zex.sevenbrowser.data.ThemeMode
import com.zex.sevenbrowser.data.UrlUtils
import com.zex.sevenbrowser.ui.BrowserEvent
import com.zex.sevenbrowser.ui.BrowserScreen
import com.zex.sevenbrowser.ui.BrowserViewModel
import com.zex.sevenbrowser.ui.theme.SevenBrowserTheme

class MainActivity : ComponentActivity() {
    private val viewModel: BrowserViewModel by viewModels()
    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = pendingFileCallback ?: return@registerForActivityResult
        pendingFileCallback = null
        val uris = if (result.resultCode == RESULT_OK) {
            val data = result.data
            when {
                data?.clipData != null -> {
                    val clip = data.clipData!!
                    Array(clip.itemCount) { idx -> clip.getItemAt(idx).uri }
                }
                data?.data != null -> arrayOf(data.data!!)
                else -> null
            }
        } else {
            null
        }
        callback.onReceiveValue(uris)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!viewModel.goBack()) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })

        handleIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }
            val isIncognito = uiState.activeTab?.isIncognito == true
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(useDark) {
                viewModel.syncDarkMode(useDark)
            }

            LaunchedEffect(Unit) {
                viewModel.events.collect { event ->
                    when (event) {
                        is BrowserEvent.Message -> snackbarHostState.showSnackbar(event.text)
                        is BrowserEvent.SharePage -> {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, event.title)
                                putExtra(Intent.EXTRA_TEXT, event.url)
                            }
                            runCatching {
                                startActivity(Intent.createChooser(shareIntent, "Share page"))
                            }
                        }
                        is BrowserEvent.OpenExternal -> {
                            runCatching { startActivity(event.intent) }
                                .onFailure {
                                    snackbarHostState.showSnackbar("No app found to open this link")
                                }
                        }
                        is BrowserEvent.LaunchFileChooser -> {
                            pendingFileCallback?.onReceiveValue(null)
                            pendingFileCallback = event.callback
                            runCatching {
                                fileChooserLauncher.launch(event.params.createIntent())
                            }.onFailure {
                                pendingFileCallback?.onReceiveValue(null)
                                pendingFileCallback = null
                                snackbarHostState.showSnackbar("Could not open file picker")
                            }
                        }
                    }
                }
            }

            SevenBrowserTheme(darkTheme = useDark, incognito = isIncognito) {
                BrowserScreen(
                    uiState = uiState,
                    settings = settings,
                    snackbarHostState = snackbarHostState,
                    viewModel = viewModel
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshZtdmAvailability()
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppStopping()
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.dataString?.let { viewModel.handleIncomingUrl(it) }
            }
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                UrlUtils.extractFirstHttpUrl(text)?.let { viewModel.handleIncomingUrl(it) }
            }
        }
    }
}
