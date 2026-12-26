package com.hackqing.scale.ui.theme

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.hackqing.scale.R

fun languageContext(base: Context): Context {
    if (Build.VERSION.SDK_INT >= 33) return base
    val tag = base.getSharedPreferences("app_language", Context.MODE_PRIVATE).getString("tag", "").orEmpty()
    val locales = if (tag.isEmpty()) base.resources.configuration.locales else LocaleList.forLanguageTags(tag)
    LocaleList.setDefault(locales)
    if (tag.isEmpty()) return base
    return base.createConfigurationContext(Configuration(base.resources.configuration).apply {
        setLocales(locales)
    })
}

@Composable
fun LanguageSettings() {
    val context = LocalContext.current
    val activity = context as? Activity
    val prefs = remember(context) { context.getSharedPreferences("app_language", Context.MODE_PRIVATE) }
    val tag = if (Build.VERSION.SDK_INT >= 33) {
        context.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags()
    } else prefs.getString("tag", "").orEmpty()
    var open by remember { mutableStateOf(false) }
    val labels = listOf(stringResource(R.string.language_system), "简体中文", "English")
    val tags = listOf("", "zh-CN", "en")
    val selected = tags.indexOf(tag).coerceAtLeast(0)
    SettingsAction(stringResource(R.string.language_title), labels[selected]) { open = true }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(stringResource(R.string.language_title)) },
        text = {
            androidx.compose.foundation.layout.Column {
                tags.forEachIndexed { index, value ->
                    TextButton(onClick = {
                        open = false
                        if (value != tag) {
                            if (Build.VERSION.SDK_INT >= 33) {
                                context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(value)
                            } else {
                                check(prefs.edit().putString("tag", value).commit())
                                activity?.recreate()
                            }
                        }
                    }) { Text((if (selected == index) "✓  " else "") + labels[index]) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
}
