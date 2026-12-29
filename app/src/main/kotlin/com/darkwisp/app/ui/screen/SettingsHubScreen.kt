package com.darkwisp.app.ui.screen

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.darkwisp.app.BuildConfig
import com.darkwisp.app.MainActivity
import com.darkwisp.app.R
import com.darkwisp.app.SafeStartupGuard
import com.darkwisp.app.repo.InterfacePreferences
import com.darkwisp.app.ui.component.FormaIcon as Icon
import com.darkwisp.app.ui.component.FormaTopAppBar as TopAppBar
import com.darkwisp.app.ui.theme.FormaAppearance

private const val POSTILLA_PRIVACY_URL =
    "https://github.com/isolabellart/Postilla/blob/staging/postilla-v2.0.29-security-20261212/docs/PRIVACY.md"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHubScreen(
    prefs: InterfacePreferences,
    account: String,
    appearance: FormaAppearance,
    onSelectAppearance: (FormaAppearance) -> Unit,
    onChanged: () -> Unit,
    onLegacyDmChanged: () -> Unit,
    notificationControls: @Composable () -> Unit,
    onBack: () -> Unit,
    onInterface: () -> Unit,
    onTranslations: () -> Unit,
    onNotifications: () -> Unit,
    onRelays: () -> Unit,
    onMediaServers: () -> Unit,
    onMediaCenter: () -> Unit,
    onLivingMark: () -> Unit,
    onKeys: () -> Unit,
    onSafety: () -> Unit,
    onPow: () -> Unit,
    onSocialGraph: () -> Unit,
    onCustomEmojis: () -> Unit,
    onPaymentTargets: () -> Unit,
    onRelayHealth: () -> Unit,
    onConsole: () -> Unit
) {
    var open by rememberSaveable(account) { mutableStateOf<String?>(null) }
    val scroll = key(account) { rememberScrollState() }
    val performance = androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(false)
    }
    val images = androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(false)
    }
    if (images.value) {
        BackHandler { images.value = false }
        com.darkwisp.app.images.ImageSettingsScreen { images.value = false }
        return
    }
    if (performance.value) {
        BackHandler { performance.value = false }
        com.darkwisp.app.performance.PerformanceScreen(
            back = { performance.value = false }, images = { images.value = true },
            relayHealth = onRelayHealth, appearance = onInterface
        )
        return
    }
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    R1Heading(R.drawable.studio01_i012, stringResource(R.string.drawer_settings))
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(scroll)
            .padding(horizontal = 15.dp).padding(top = 8.dp, bottom = 96.dp)) {
            R1Accordion(open, { open = it }) { group ->
                when (group) {
                    R1Group.LOOK -> {
                        R1Interface(prefs, appearance, onSelectAppearance, onChanged)
                        R1Link(R.string.r1_more, onInterface)
                    }
                    R1Group.LANGUAGE -> {
                        R1Language(prefs)
                        R1Link(R.string.drawer_translations, onTranslations)
                    }
                    R1Group.ALERTS -> {
                        notificationControls()
                        R1Link(R.string.r1_more, onNotifications)
                    }
                    R1Group.CONTENT -> {
                        R1Link(R.string.drawer_social_graph, onSocialGraph)
                        R1Link(R.string.drawer_custom_emojis, onCustomEmojis)
                        R1Link(R.string.drawer_proof_of_work, onPow)
                        R1Link(R.string.drawer_media_servers, onMediaServers)
                        R1Link(R.string.drawer_media_center, onMediaCenter)
                        R1Link(R.string.living_mark_title, onLivingMark)
                    }
                    R1Group.PRIVACY -> {
                        R1Link(R.string.drawer_keys, onKeys)
                        R1Link(R.string.drawer_safety, onSafety)
                        R1Link(R.string.drawer_privacy_security) {
                            runCatching { uriHandler.openUri(POSTILLA_PRIVACY_URL) }.onFailure {
                                Toast.makeText(context, R.string.r1_failed, Toast.LENGTH_LONG).show()
                            }
                        }
                        val legacy by prefs.legacyDmEnabled.collectAsState()
                        R1Check(R.string.settings_legacy_dm_title, legacy) {
                            prefs.setLegacyDmEnabled(it)
                            onLegacyDmChanged()
                        }
                        Text(stringResource(R.string.settings_legacy_dm_description),
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp))
                        R1Link(R.string.drawer_payment_targets, onPaymentTargets)
                    }
                    R1Group.RELAYS -> {
                        R1Link(R.string.drawer_relays, onRelays)
                        R1Link(R.string.drawer_relay_health, onRelayHealth)
                    }
                    R1Group.PERFORMANCE -> {
                        R1Link(R.string.image_settings) { images.value = true }
                        R1Link(R.string.perf_title) { performance.value = true }
                        R1Link(R.string.drawer_console, onConsole)
                        if (BuildConfig.BUILD_TYPE == "staging") {
                            R1Link(R.string.safe_start_test_title) {
                                if (SafeStartupGuard.requestPreviewTest(context)) {
                                    context.startActivity(Intent(context, MainActivity::class.java)
                                        .setAction(Intent.ACTION_MAIN)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                                } else {
                                    Toast.makeText(context, R.string.safe_start_retry_failed, Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                    R1Group.INFO -> R1Info()
                }
            }
        }
    }
}
