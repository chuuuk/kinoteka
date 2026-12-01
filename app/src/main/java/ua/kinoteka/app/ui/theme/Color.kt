package ua.kinoteka.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import ua.kinoteka.app.data.model.ColorPalette

val ImdbGold = Color(0xFFF5B400)

// --- 1. Блакитна (Default) ---
val SkyBlueLightScheme = lightColorScheme(
    primary = Color(0xFF1B64D8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDDEBFF),
    onPrimaryContainer = Color(0xFF0A2E6E),
    secondary = Color(0xFF426799),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE4EFFC),
    onSecondaryContainer = Color(0xFF17365D),
    tertiary = Color(0xFF2E7BB8),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF8FBFF),
    onBackground = Color(0xFF131B26),
    surface = Color(0xFFF8FBFF),
    onSurface = Color(0xFF131B26),
    surfaceVariant = Color(0xFFEAF2FC),
    onSurfaceVariant = Color(0xFF4A596E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F7FE),
    surfaceContainer = Color(0xFFECF3FC),
    surfaceContainerHigh = Color(0xFFE3EDFA),
    surfaceContainerHighest = Color(0xFFD8E6F7),
    outline = Color(0xFF9FB4CC),
    outlineVariant = Color(0xFFD3E2F2),
    error = Color(0xFFC62828),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

val SkyBlueDarkScheme = darkColorScheme(
    primary = Color(0xFF82C8FF),
    onPrimary = Color(0xFF003258),
    primaryContainer = Color(0xFF103F6E),
    onPrimaryContainer = Color(0xFFD4ECFF),
    secondary = Color(0xFFA7C8E8),
    onSecondary = Color(0xFF0E324F),
    secondaryContainer = Color(0xFF1B3A54),
    onSecondaryContainer = Color(0xFFD5E9FA),
    tertiary = Color(0xFF9AD5FF),
    onTertiary = Color(0xFF003549),
    background = Color(0xFF0F141B),
    onBackground = Color(0xFFE6EEF7),
    surface = Color(0xFF0F141B),
    onSurface = Color(0xFFE6EEF7),
    surfaceVariant = Color(0xFF1B2430),
    onSurfaceVariant = Color(0xFFA5B5C7),
    surfaceContainerLowest = Color(0xFF0A0E14),
    surfaceContainerLow = Color(0xFF141B24),
    surfaceContainer = Color(0xFF19222D),
    surfaceContainerHigh = Color(0xFF202B38),
    surfaceContainerHighest = Color(0xFF283544),
    outline = Color(0xFF4C5E72),
    outlineVariant = Color(0xFF2A3645),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

// --- 2. Синя (Deep classic blue) ---
val DeepBlueLightScheme = lightColorScheme(
    primary = Color(0xFF164396),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9E2FF),
    onPrimaryContainer = Color(0xFF001945),
    secondary = Color(0xFF4E5E7E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2E8F8),
    onSecondaryContainer = Color(0xFF172742),
    background = Color(0xFFFAFBFD),
    onBackground = Color(0xFF151922),
    surface = Color(0xFFFAFBFD),
    onSurface = Color(0xFF151922),
    surfaceVariant = Color(0xFFE8ECF5),
    onSurfaceVariant = Color(0xFF495164),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F5FA),
    surfaceContainer = Color(0xFFECEFF7),
    surfaceContainerHigh = Color(0xFFE4E8F2),
    surfaceContainerHighest = Color(0xFFDCE1EE),
    outline = Color(0xFF98A2B8),
    outlineVariant = Color(0xFFD2D8E6)
)

val DeepBlueDarkScheme = darkColorScheme(
    primary = Color(0xFF8AB4F8),
    onPrimary = Color(0xFF002B6C),
    primaryContainer = Color(0xFF123678),
    onPrimaryContainer = Color(0xFFD9E2FF),
    secondary = Color(0xFFB5C4E4),
    onSecondary = Color(0xFF1F2F4C),
    secondaryContainer = Color(0xFF253450),
    onSecondaryContainer = Color(0xFFDAE3FA),
    background = Color(0xFF10131A),
    onBackground = Color(0xFFE4E7F0),
    surface = Color(0xFF10131A),
    onSurface = Color(0xFFE4E7F0),
    surfaceVariant = Color(0xFF1D222E),
    onSurfaceVariant = Color(0xFFA7B0C4),
    surfaceContainerLowest = Color(0xFF0B0E14),
    surfaceContainerLow = Color(0xFF151922),
    surfaceContainer = Color(0xFF1B202C),
    surfaceContainerHigh = Color(0xFF222836),
    surfaceContainerHighest = Color(0xFF2A3142),
    outline = Color(0xFF4E576B),
    outlineVariant = Color(0xFF2B3242)
)

// --- 3. Лавандова (Soft pastel lavender) ---
val LavenderLightScheme = lightColorScheme(
    primary = Color(0xFF6B5698),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEBDDFF),
    onPrimaryContainer = Color(0xFF26124E),
    secondary = Color(0xFF675A7B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEFE6FA),
    onSecondaryContainer = Color(0xFF231834),
    background = Color(0xFFFDFBFF),
    onBackground = Color(0xFF1C1922),
    surface = Color(0xFFFDFBFF),
    onSurface = Color(0xFF1C1922),
    surfaceVariant = Color(0xFFF0EAF8),
    onSurfaceVariant = Color(0xFF564D63),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F2FC),
    surfaceContainer = Color(0xFFF2ECF9),
    surfaceContainerHigh = Color(0xFFECE4F5),
    surfaceContainerHighest = Color(0xFFE5DCF0),
    outline = Color(0xFFA89BB8),
    outlineVariant = Color(0xFFDFD4EC)
)

val LavenderDarkScheme = darkColorScheme(
    primary = Color(0xFFD4BCFF),
    onPrimary = Color(0xFF3B2565),
    primaryContainer = Color(0xFF4E387A),
    onPrimaryContainer = Color(0xFFEBDDFF),
    secondary = Color(0xFFCCC0E0),
    onSecondary = Color(0xFF342A46),
    secondaryContainer = Color(0xFF3B314E),
    onSecondaryContainer = Color(0xFFE9DFF8),
    background = Color(0xFF131118),
    onBackground = Color(0xFFE9E4F0),
    surface = Color(0xFF131118),
    onSurface = Color(0xFFE9E4F0),
    surfaceVariant = Color(0xFF211D29),
    onSurfaceVariant = Color(0xFFB4AAC4),
    surfaceContainerLowest = Color(0xFF0E0C12),
    surfaceContainerLow = Color(0xFF191620),
    surfaceContainer = Color(0xFF201C28),
    surfaceContainerHigh = Color(0xFF282332),
    surfaceContainerHighest = Color(0xFF312B3D),
    outline = Color(0xFF5B526B),
    outlineVariant = Color(0xFF342E40)
)

// --- 4. Смарагдова (Refined emerald-sage) ---
val EmeraldLightScheme = lightColorScheme(
    primary = Color(0xFF1F6E58),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD5EDE4),
    onPrimaryContainer = Color(0xFF0A2E24),
    secondary = Color(0xFF47695E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDFEFE9),
    onSecondaryContainer = Color(0xFF143229),
    tertiary = Color(0xFF2D7A6E),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF3F8F6),
    onBackground = Color(0xFF141E1B),
    surface = Color(0xFFF3F8F6),
    onSurface = Color(0xFF141E1B),
    surfaceVariant = Color(0xFFE3EFEA),
    onSurfaceVariant = Color(0xFF455952),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEDF5F2),
    surfaceContainer = Color(0xFFE7F1ED),
    surfaceContainerHigh = Color(0xFFDFECE7),
    surfaceContainerHighest = Color(0xFFD6E6E0),
    outline = Color(0xFF93ADA3),
    outlineVariant = Color(0xFFCDE0D8)
)

val EmeraldDarkScheme = darkColorScheme(
    primary = Color(0xFF8AD8BE),
    onPrimary = Color(0xFF063729),
    primaryContainer = Color(0xFF164F3E),
    onPrimaryContainer = Color(0xFFD5EDE4),
    secondary = Color(0xFFAECBC0),
    onSecondary = Color(0xFF18352C),
    secondaryContainer = Color(0xFF223D35),
    onSecondaryContainer = Color(0xFFD8EFE6),
    tertiary = Color(0xFF9CD8CE),
    onTertiary = Color(0xFF083730),
    background = Color(0xFF0F1614),
    onBackground = Color(0xFFE4EFEA),
    surface = Color(0xFF0F1614),
    onSurface = Color(0xFFE4EFEA),
    surfaceVariant = Color(0xFF1C2824),
    onSurfaceVariant = Color(0xFFA4B8B0),
    surfaceContainerLowest = Color(0xFF0A0F0E),
    surfaceContainerLow = Color(0xFF141E1B),
    surfaceContainer = Color(0xFF1A2622),
    surfaceContainerHigh = Color(0xFF212F2B),
    surfaceContainerHighest = Color(0xFF293A35),
    outline = Color(0xFF4C635B),
    outlineVariant = Color(0xFF2B3B35)
)

// --- 5. Бургунді (Deep wine/burgundy) ---
val BurgundyLightScheme = lightColorScheme(
    primary = Color(0xFF831D3B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD9E1),
    onPrimaryContainer = Color(0xFF390616),
    secondary = Color(0xFF7A535E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFBE3E9),
    onSecondaryContainer = Color(0xFF2E141C),
    background = Color(0xFFFFFBFC),
    onBackground = Color(0xFF21181B),
    surface = Color(0xFFFFFBFC),
    onSurface = Color(0xFF21181B),
    surfaceVariant = Color(0xFFF6E9ED),
    onSurfaceVariant = Color(0xFF614B52),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFCF2F4),
    surfaceContainer = Color(0xFFF7EBEF),
    surfaceContainerHigh = Color(0xFFF2E3E7),
    surfaceContainerHighest = Color(0xFFECDAE0),
    outline = Color(0xFFB59AA2),
    outlineVariant = Color(0xFFE6D0D7)
)

val BurgundyDarkScheme = darkColorScheme(
    primary = Color(0xFFFFB1C2),
    onPrimary = Color(0xFF560A23),
    primaryContainer = Color(0xFF6D1330),
    onPrimaryContainer = Color(0xFFFFD9E1),
    secondary = Color(0xFFE3BCC6),
    onSecondary = Color(0xFF42262F),
    secondaryContainer = Color(0xFF4C2E37),
    onSecondaryContainer = Color(0xFFFFDCE5),
    background = Color(0xFF161012),
    onBackground = Color(0xFFF0E4E7),
    surface = Color(0xFF161012),
    onSurface = Color(0xFFF0E4E7),
    surfaceVariant = Color(0xFF261C20),
    onSurfaceVariant = Color(0xFFC2ABB2),
    surfaceContainerLowest = Color(0xFF100B0D),
    surfaceContainerLow = Color(0xFF1D1518),
    surfaceContainer = Color(0xFF241B1E),
    surfaceContainerHigh = Color(0xFF2D2226),
    surfaceContainerHighest = Color(0xFF372A2F),
    outline = Color(0xFF68535A),
    outlineVariant = Color(0xFF3D2E33)
)

fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0B0E),
    surfaceContainer = Color(0xFF111318),
    surfaceContainerHigh = Color(0xFF181B22),
    surfaceContainerHighest = Color(0xFF20242D),
    surfaceVariant = Color(0xFF151820),
    outlineVariant = Color(0xFF262B36)
)

fun paletteSwatchColor(palette: ColorPalette, isDark: Boolean, customSeedArgb: Long = 0xFF1B64D8L): Color = when (palette) {
    ColorPalette.SKY_BLUE -> if (isDark) Color(0xFF82C8FF) else Color(0xFF1B64D8)
    ColorPalette.SYSTEM -> if (isDark) Color(0xFFA8C7FA) else Color(0xFF4A6FA5)
    ColorPalette.BLUE -> if (isDark) Color(0xFF8AB4F8) else Color(0xFF164396)
    ColorPalette.LAVENDER -> if (isDark) Color(0xFFD4BCFF) else Color(0xFF6B5698)
    ColorPalette.EMERALD -> if (isDark) Color(0xFF8AD8BE) else Color(0xFF1F6E58)
    ColorPalette.BURGUNDY -> if (isDark) Color(0xFFFFB1C2) else Color(0xFF831D3B)
    ColorPalette.CUSTOM -> Color(customSeedArgb)
}

fun customColorScheme(seedColor: Color, isDark: Boolean): ColorScheme {
    return if (isDark) {
        val primary = lerp(seedColor, Color.White, 0.36f)
        val onPrimary = if (primary.luminance() > 0.45f) Color(0xFF101318) else Color.White
        val primaryContainer = lerp(seedColor, Color(0xFF12141A), 0.52f)
        val onPrimaryContainer = lerp(seedColor, Color.White, 0.78f)
        val bg = lerp(Color(0xFF101217), seedColor, 0.04f)
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = lerp(primary, Color(0xFFCBD5E1), 0.3f),
            onSecondary = Color(0xFF141820),
            secondaryContainer = lerp(primaryContainer, Color(0xFF1D222B), 0.4f),
            onSecondaryContainer = onPrimaryContainer,
            tertiary = lerp(primary, Color.White, 0.2f),
            background = bg,
            onBackground = Color(0xFFE9EDF4),
            surface = bg,
            onSurface = Color(0xFFE9EDF4),
            surfaceVariant = lerp(Color(0xFF1C2029), seedColor, 0.08f),
            onSurfaceVariant = Color(0xFFADB6C6),
            surfaceContainerLowest = Color(0xFF0A0C10),
            surfaceContainerLow = lerp(Color(0xFF151820), seedColor, 0.05f),
            surfaceContainer = lerp(Color(0xFF1B1F29), seedColor, 0.07f),
            surfaceContainerHigh = lerp(Color(0xFF222734), seedColor, 0.09f),
            surfaceContainerHighest = lerp(Color(0xFF2A303F), seedColor, 0.11f),
            outline = Color(0xFF535D70),
            outlineVariant = lerp(Color(0xFF2B3240), seedColor, 0.12f)
        )
    } else {
        val primary = if (seedColor.luminance() > 0.65f) lerp(seedColor, Color(0xFF111827), 0.35f) else seedColor
        val onPrimary = if (primary.luminance() > 0.5f) Color(0xFF111827) else Color.White
        val primaryContainer = lerp(primary, Color.White, 0.82f)
        val onPrimaryContainer = lerp(primary, Color.Black, 0.62f)
        val bg = lerp(Color(0xFFFBFCFE), primary, 0.025f)
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = lerp(primary, Color(0xFF475569), 0.4f),
            onSecondary = Color.White,
            secondaryContainer = lerp(primary, Color.White, 0.88f),
            onSecondaryContainer = onPrimaryContainer,
            tertiary = lerp(primary, Color(0xFF0EA5E9), 0.25f),
            background = bg,
            onBackground = Color(0xFF141821),
            surface = bg,
            onSurface = Color(0xFF141821),
            surfaceVariant = lerp(Color(0xFFEEF2F8), primary, 0.06f),
            onSurfaceVariant = Color(0xFF4C5667),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = lerp(Color(0xFFF4F7FB), primary, 0.04f),
            surfaceContainer = lerp(Color(0xFFEDF2F9), primary, 0.065f),
            surfaceContainerHigh = lerp(Color(0xFFE5ECF6), primary, 0.09f),
            surfaceContainerHighest = lerp(Color(0xFFDCE5F2), primary, 0.11f),
            outline = Color(0xFF9AA7BA),
            outlineVariant = lerp(Color(0xFFD5DFEC), primary, 0.12f)
        )
    }
}
