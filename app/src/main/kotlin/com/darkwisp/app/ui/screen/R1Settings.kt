package com.darkwisp.app.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.darkwisp.app.BuildConfig
import com.darkwisp.app.R
import com.darkwisp.app.repo.InterfacePreferences
import com.darkwisp.app.repo.InterfacePreferences.TranslationEngine
import com.darkwisp.app.repo.LocaleRepository
import com.darkwisp.app.repo.PostillaUpdateManager
import com.darkwisp.app.ui.component.HapticHelper
import com.darkwisp.app.ui.component.PostillaDropdownMenu
import com.darkwisp.app.ui.theme.FormaAppearance
import com.darkwisp.app.ui.theme.FormaTextSize
import com.darkwisp.app.util.SigningCertificateIdentity
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal enum class R1Group(val label: Int, val icon: Int) {
    LOOK(R.string.drawer_interface, R.drawable.studio01_i095),
    LANGUAGE(R.string.r1_language, R.drawable.studio01_i097),
    ALERTS(R.string.nav_notifications, R.drawable.studio01_i004),
    CONTENT(R.string.r1_content, R.drawable.studio01_i017),
    PRIVACY(R.string.drawer_privacy_security, R.drawable.studio01_i085),
    RELAYS(R.string.drawer_relays, R.drawable.forma_relays),
    PERFORMANCE(R.string.r1_performance, R.drawable.studio01_i098),
    INFO(R.string.r1_about, R.drawable.studio01_i036)
}

internal fun nextGroup(open: String?, clicked: String): String? = if (open == clicked) null else clicked
private val rule = Color(0x44817C70)
private val copper = Color(0xFFB8734F)

@Composable
internal fun R1Accordion(open: String?, onChange: (String?) -> Unit, content: @Composable (R1Group) -> Unit) {
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    val panel = if (dark) Color(0xFF353733) else Color(0xFFEDE7DB)
    R1Group.entries.forEach { group ->
        key(group) {
            val expanded = open == group.name
            val tint = if (expanded) r1Accent() else MaterialTheme.colorScheme.onBackground
            val rotation by animateFloatAsState(if (expanded) 180f else 0f, tween(200), label = "arrow")
            Column(Modifier.fillMaxWidth()
                .then(if (expanded) Modifier.clip(RoundedCornerShape(14.dp)).background(panel) else Modifier)
                .animateContentSize(tween(230))) {
                Row(Modifier.fillMaxWidth().heightIn(min = 57.dp)
                    .semantics { heading(); selected = expanded }
                    .clickable(role = Role.Button) { onChange(nextGroup(open, group.name)) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(painterResource(group.icon), null, Modifier.size(22.dp), tint)
                    Text(stringResource(group.label), Modifier.weight(1f), color = tint,
                        style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Icon(Icons.Default.KeyboardArrowDown, null, Modifier.rotate(rotation), tint)
                }
                if (expanded) {
                    Column(Modifier.padding(horizontal = 12.dp)) { content(group) }
                } else HorizontalDivider(color = rule)
            }
        }
    }
}

@Composable
private fun SettingRow(label: Int, modifier: Modifier = Modifier, tail: @Composable RowScope.() -> Unit) {
    HorizontalDivider(color = rule)
    Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).then(modifier).padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        tail()
    }
}

@Composable
internal fun R1Link(label: Int, action: () -> Unit) {
    SettingRow(label, Modifier.clickable(role = Role.Button, onClick = action)) {
        Text("↗", color = r1Accent())
    }
}

@Composable
internal fun R1Check(label: Int, checked: Boolean, enabled: Boolean = true, change: (Boolean) -> Unit) {
    SettingRow(label, Modifier.toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = change)) {
        Checkbox(checked, null, enabled = enabled, colors = CheckboxDefaults.colors(checkedColor = copper, checkmarkColor = Color.White))
    }
}

@Composable
private fun Choice(label: Int, options: List<String>, current: Int, choose: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    SettingRow(label, Modifier.clickable(role = Role.Button) { expanded = true }) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Text(options.getOrNull(current).orEmpty(), style = MaterialTheme.typography.bodyMedium)
            PostillaDropdownMenu(expanded, { expanded = false }) {
                options.forEachIndexed { index, text ->
                    DropdownMenuItem(text = { Text(text) }, modifier = Modifier.semantics { selected = index == current },
                        onClick = { expanded = false; if (current != index) choose(index) })
                }
            }
        }
        Icon(Icons.Default.KeyboardArrowDown, null, Modifier.size(20.dp))
    }
}

@Composable
internal fun R1Interface(prefs: InterfacePreferences, appearance: FormaAppearance,
    chooseAppearance: (FormaAppearance) -> Unit, changed: () -> Unit) {
    val themes = FormaAppearance.entries.map {
        stringResource(when (it) {
            FormaAppearance.LIGHT -> R.string.postilla_theme_light
            FormaAppearance.SEMI_DARK -> R.string.forma_theme_semi_dark
            FormaAppearance.DARK -> R.string.postilla_theme_dark
        })
    }
    Choice(R.string.r1_theme, themes, appearance.ordinal) { chooseAppearance(FormaAppearance.entries[it]) }
    var size by remember(prefs) { mutableIntStateOf(prefs.getTextSize().ordinal) }
    val description = stringResource(R.string.settings_text_size)
    val current = stringResource(when (FormaTextSize.entries[size]) {
        FormaTextSize.SMALL -> R.string.forma_text_small
        FormaTextSize.MEDIUM -> R.string.forma_text_medium
        FormaTextSize.LARGE -> R.string.forma_text_large
    })
    SettingRow(R.string.settings_text_size) {
        Slider(value = size.toFloat(), onValueChange = {
            val next = it.roundToInt().coerceIn(0, 2)
            if (size != next) {
                size = next
                prefs.setTextSize(FormaTextSize.entries[next])
                changed()
            }
        }, steps = 1, valueRange = 0f..2f, colors = SliderDefaults.colors(thumbColor = copper, activeTrackColor = copper),
            modifier = Modifier.weight(1f).semantics { contentDescription = description; stateDescription = current })
    }
    var bars by remember(prefs) { mutableStateOf(prefs.isFeedChromeAutoHideEnabled()) }
    var haptic by remember(prefs) { mutableStateOf(prefs.isHapticFeedbackEnabled()) }
    R1Check(R.string.r1_bars, bars) { bars = it; prefs.setFeedChromeAutoHideEnabled(it); changed() }
    R1Check(R.string.settings_haptic_feedback, haptic) {
        haptic = it
        prefs.setHapticFeedbackEnabled(it)
        HapticHelper.setEnabled(it)
        changed()
    }
}

@Composable
internal fun R1Language(prefs: InterfacePreferences) {
    val context = LocalContext.current
    val languages = LocaleRepository.supportedLanguages
    var language by remember(prefs) { mutableStateOf(prefs.getLanguage()) }
    Choice(R.string.settings_language, languages.map { it.displayName }, languages.indexOfFirst { it.code == language }) {
        language = languages[it].code
        prefs.setLanguage(language)
        LocaleRepository.applyLanguage(context.applicationContext, language)
    }
    var engine by remember(prefs) { mutableStateOf(prefs.getTranslationEngine()) }
    Choice(R.string.translation_service, TranslationEngine.entries.map {
        if (it == TranslationEngine.MOZILLA) stringResource(R.string.translation_engine_mozilla) else "DeepL"
    }, engine.ordinal) {
        engine = TranslationEngine.entries[it]
        prefs.setTranslationEngine(engine)
    }
}

@Composable
private fun R1SigningCertificate() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val certificates by produceState<List<String>?>(initialValue = null, key1 = appContext) {
        value = SigningCertificateIdentity.readCurrent(appContext)
    }

    HorizontalDivider(color = rule)
    Column(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(stringResource(R.string.r1_signing_certificate), style = MaterialTheme.typography.bodyMedium)
        when (val current = certificates) {
            null -> Text(stringResource(R.string.r1_certificate_reading), style = MaterialTheme.typography.bodySmall)
            else -> if (current.isEmpty()) {
                Text(stringResource(R.string.postilla_not_available), style = MaterialTheme.typography.bodySmall)
            } else {
                current.forEach { fingerprint ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            fingerprint.chunked(32).joinToString("\n"),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                textDirection = TextDirection.Ltr
                            )
                        )
                        IconButton(
                            onClick = {
                                val copied = try {
                                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                                    if (clipboard == null) false else {
                                        clipboard.setPrimaryClip(
                                            ClipData.newPlainText(
                                                context.getString(R.string.r1_signing_certificate),
                                                fingerprint
                                            )
                                        )
                                        true
                                    }
                                } catch (_: RuntimeException) {
                                    false
                                }
                                Toast.makeText(
                                    context,
                                    if (copied) R.string.r1_fingerprint_copied
                                    else R.string.r1_fingerprint_copy_failed,
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                painterResource(R.drawable.forma_copy),
                                contentDescription = stringResource(R.string.r1_copy_fingerprint),
                                modifier = Modifier.size(22.dp),
                                tint = r1Accent()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun R1Info() {
    val context = LocalContext.current
    val handler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val repo = "https://github.com/isolabellart/Postilla"
    fun open(url: String) {
        runCatching { handler.openUri(url) }.onFailure {
            Toast.makeText(context, R.string.r1_failed, Toast.LENGTH_LONG).show()
        }
    }
    var checking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    SettingRow(R.string.r1_version) { Text("${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})") }
    R1SigningCertificate()
    SettingRow(if (checking) R.string.settings_update_checking else R.string.settings_check_for_updates,
        Modifier.clickable(enabled = !checking, role = Role.Button) {
            if (BuildConfig.BUILD_TYPE == "staging") {
                open("$repo/actions/workflows/postilla-staging.yml")
            } else {
                checking = true
                scope.launch {
                    try {
                        val success = PostillaUpdateManager.checkIfDue(context, forceCheck = true)
                        val offer = PostillaUpdateManager.availableUpdate.value
                        status = when {
                            !success -> context.getString(R.string.settings_update_check_failed)
                            offer != null -> context.getString(R.string.settings_update_check_available, offer.versionName)
                            else -> context.getString(R.string.settings_update_check_up_to_date)
                        }
                    } finally { checking = false }
                }
            }
        }) { if (checking) CircularProgressIndicator(Modifier.size(20.dp)) else Text("↗") }
    if (status.isNotEmpty()) Text(status, style = MaterialTheme.typography.bodySmall)
    R1Link(R.string.r1_source) { open(repo) }
    R1Link(R.string.r1_store) { open("https://zapstore.dev/apps/com.isolabellart.darkwispenhanced") }
    R1Link(R.string.r1_changes) { open("$repo/releases") }
    R1Link(R.string.r1_credits) { open("$repo/blob/45228a5e68be6376ab863f2624883551a5801028/THIRD_PARTY_NOTICES.md") }
}
