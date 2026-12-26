package com.hackqing.scale.ui.theme

import android.app.Activity
import android.content.Context
import android.content.res.Resources
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.fonts.Font as PlatformFont
import android.graphics.fonts.FontFamily as PlatformFontFamily
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.hackqing.scale.R
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme

private enum class Mode(@StringRes val label: Int) {
    System(R.string.appearance_system), Light(R.string.appearance_light), Dark(R.string.appearance_dark),
}

private enum class Palette(@StringRes val label: Int, val seed: Long) {
    Dynamic(R.string.appearance_dynamic, 0xFF6750A4),
    Tidal(R.string.appearance_tidal, 0xFF4285F4),
    Emerald(R.string.appearance_emerald, 0xFF0F9D58),
    Amber(R.string.appearance_amber, 0xFFF4B400),
    Strawberry(R.string.appearance_strawberry, 0xFFE91E63),
    Lavender(R.string.appearance_lavender, 0xFF6D41C8),
}

private class AppearancePreferences(context: Context) {
    private val preferences = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    var mode by mutableStateOf(Mode.entries.firstOrNull { it.name == preferences.getString("mode", null) } ?: Mode.System)
        private set
    var palette by mutableStateOf(Palette.entries.firstOrNull { it.name == preferences.getString("palette", null) } ?: Palette.Dynamic)
        private set

    fun selectMode(value: Mode) {
        mode = value
        preferences.edit().putString("mode", value.name).apply()
    }

    fun selectPalette(value: Palette) {
        palette = value
        preferences.edit().putString("palette", value.name).apply()
    }
}

private val LocalAppearance = staticCompositionLocalOf<AppearancePreferences?> { null }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppearanceTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val typography = remember(context.resources) { appTypography(appFont(context.resources)) }
    val appearance = remember(context.applicationContext) { AppearancePreferences(context.applicationContext) }
    val dark = when (appearance.mode) {
        Mode.System -> isSystemInDarkTheme()
        Mode.Light -> false
        Mode.Dark -> true
    }
    val palette = appearance.palette
    val colors = if (palette == Palette.Dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        rememberDynamicColorScheme(seedColor = Color(palette.seed), isDark = dark, style = PaletteStyle.TonalSpot)
    }
    val scheme = if (palette == Palette.Dynamic) colors else colors.copy(
        background = lerp(colors.background, colors.primary, 0.06f),
        surface = lerp(colors.surface, colors.primary, 0.045f),
        surfaceContainerLowest = lerp(colors.surfaceContainerLowest, colors.primaryContainer, 0.035f),
        surfaceContainerLow = lerp(colors.surfaceContainerLow, colors.primaryContainer, 0.075f),
        surfaceContainer = lerp(colors.surfaceContainer, colors.primaryContainer, 0.11f),
        surfaceContainerHigh = lerp(colors.surfaceContainerHigh, colors.primaryContainer, 0.15f),
        surfaceContainerHighest = lerp(colors.surfaceContainerHighest, colors.primaryContainer, 0.19f),
    )
    val view = LocalView.current
    val window = (context as? Activity)?.window
    if (!view.isInEditMode && window != null) {
        SideEffect {
            window.setBackgroundDrawable(ColorDrawable(scheme.surface.toArgb()))
            with(WindowCompat.getInsetsController(window, view)) {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CompositionLocalProvider(LocalAppearance provides appearance) {
        MaterialExpressiveTheme(colorScheme = scheme, typography = typography, shapes = AppShapes, content = content)
    }
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val FiraFallback = FontFamily(
    Font(R.font.fira_sans_regular, weight = FontWeight.Normal),
    Font(R.font.fira_sans_medium, weight = FontWeight.Medium),
    Font(R.font.fira_sans_semibold, weight = FontWeight.SemiBold),
    Font(R.font.fira_sans_bold, weight = FontWeight.Bold),
)

private fun appFont(resources: Resources): FontFamily {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return FiraFallback
    val latin = PlatformFontFamily.Builder(PlatformFont.Builder(resources, R.font.fira_sans_regular).build())
        .addFont(PlatformFont.Builder(resources, R.font.fira_sans_medium).build())
        .addFont(PlatformFont.Builder(resources, R.font.fira_sans_semibold).build())
        .addFont(PlatformFont.Builder(resources, R.font.fira_sans_bold).build())
        .build()
    val chinese = PlatformFontFamily.Builder(PlatformFont.Builder(resources, R.font.lxgw_neo_xihei).build()).build()
    val typeface = Typeface.CustomFallbackBuilder(latin).addCustomFallback(chinese).build()
    return FontFamily(typeface)
}

private fun appTypography(font: FontFamily): Typography {
    fun type(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
        TextStyle(fontFamily = font, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

    return Typography(
        displayLarge = type(28, 32, FontWeight.Bold),
        displayMedium = type(24, 28, FontWeight.Bold),
        displaySmall = type(20, 24, FontWeight.SemiBold),
        headlineLarge = type(18, 22, FontWeight.Bold),
        headlineMedium = type(16, 20, FontWeight.SemiBold),
        headlineSmall = type(15, 19, FontWeight.SemiBold),
        titleLarge = type(22, 28, FontWeight.SemiBold),
        titleMedium = type(16, 22, FontWeight.SemiBold),
        titleSmall = type(14, 20, FontWeight.Medium),
        bodyLarge = type(16, 24),
        bodyMedium = type(14, 20),
        bodySmall = type(12, 16),
        labelLarge = type(13, 18, FontWeight.Medium),
        labelMedium = type(12, 16, FontWeight.Medium),
        labelSmall = type(11, 14, FontWeight.Medium),
    )
}

private enum class Page { Theme, Mode, Palette }

@Composable
fun AppearanceSettings() {
    LanguageSettings()
    val appearance = LocalAppearance.current ?: return
    var page by rememberSaveable { mutableStateOf<Page?>(null) }
    SettingsLink(
        title = stringResource(R.string.appearance_title),
        summary = stringResource(R.string.appearance_summary,
            stringResource(appearance.mode.label), stringResource(appearance.palette.label)),
        icon = Icons.Outlined.Palette,
        onClick = { page = Page.Theme },
    )
    when (page) {
        Page.Theme -> AlertDialog(
            onDismissRequest = { page = null },
            title = { Text(stringResource(R.string.appearance_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    AppearanceRow(R.string.appearance_mode, appearance.mode.label) { page = Page.Mode }
                    AppearanceRow(R.string.appearance_palette, appearance.palette.label) { page = Page.Palette }
                }
            },
            confirmButton = { TextButton(onClick = { page = null }) { Text(stringResource(R.string.appearance_done)) } },
        )
        Page.Mode -> ChoiceDialog(
            R.string.appearance_mode, Mode.entries, appearance.mode, { it.label },
            onSelect = { appearance.selectMode(it); page = Page.Theme },
            onBack = { page = Page.Theme },
        )
        Page.Palette -> ChoiceDialog(
            R.string.appearance_palette, Palette.entries, appearance.palette, { it.label },
            swatch = { if (it == Palette.Dynamic) MaterialTheme.colorScheme.primary else Color(it.seed) },
            onSelect = { appearance.selectPalette(it); page = Page.Theme },
            onBack = { page = Page.Theme },
        )
        null -> Unit
    }
}

@Composable
private fun AppearanceRow(@StringRes title: Int, @StringRes value: Int, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = Color.Transparent) {
        ListItem(
            headlineContent = { Text(stringResource(title)) },
            supportingContent = { Text(stringResource(value)) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

@Composable
private fun <T> ChoiceDialog(
    @StringRes title: Int,
    options: List<T>,
    selected: T,
    label: (T) -> Int,
    swatch: (@Composable (T) -> Color)? = null,
    onSelect: (T) -> Unit,
    onBack: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onBack,
        title = { Text(stringResource(title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                options.forEach { option ->
                    ListItem(
                        modifier = Modifier.selectable(option == selected, role = Role.RadioButton) { onSelect(option) },
                        headlineContent = { Text(stringResource(label(option))) },
                        leadingContent = { RadioButton(selected = option == selected, onClick = null) },
                        trailingContent = swatch?.let { color ->
                            { Box(Modifier.size(20.dp).background(color(option), CircleShape)) }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onBack) { Text(stringResource(R.string.appearance_back)) } },
    )
}
