package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Immutable
data class LedgerlyColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val gold: Color,
    val goldContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
    val onHeroMuted: Color,
    val heroIncomeTint: Color,
    val heroExpenseTint: Color,
    val bannerScrimTop: Color,
    val bannerScrimBottom: Color,
    val bannerAccent: Color,
    val cardBorder: Color,
)

val LocalLedgerlyColors = staticCompositionLocalOf {
    LedgerlyColors(
        income = MintJade,
        incomeContainer = SoftMintContainer,
        expense = CoralExpense,
        expenseContainer = SoftCoralContainer,
        gold = BurnishedGold,
        goldContainer = WarmGoldContainer,
        heroStart = ForestEmerald,
        heroEnd = DeepPine,
        onHero = Color.White,
        onHeroMuted = Color(0xFFBFE6D8),
        heroIncomeTint = Color(0xFF7BE8C2),
        heroExpenseTint = Color(0xFFFFB4A9),
        bannerScrimTop = Color(0x66062A20),
        bannerScrimBottom = Color(0xCC062A20),
        bannerAccent = LuminousGold,
        cardBorder = SubtleStoneOutline,
    )
}

private val LightLedgerlyExtended = LedgerlyColors(
    income = MintJade,
    incomeContainer = SoftMintContainer,
    expense = CoralExpense,
    expenseContainer = SoftCoralContainer,
    gold = BurnishedGold,
    goldContainer = WarmGoldContainer,
    heroStart = ForestEmerald,
    heroEnd = DeepPine,
    onHero = Color.White,
    onHeroMuted = Color(0xFFC0E8DA),
    heroIncomeTint = Color(0xFF7BE8C2),
    heroExpenseTint = Color(0xFFFFB4A9),
    bannerScrimTop = Color(0x66062A20),
    bannerScrimBottom = Color(0xCC062A20),
    bannerAccent = LuminousGold,
    cardBorder = SubtleStoneOutline,
)

private val DarkLedgerlyExtended = LedgerlyColors(
    income = LuminousMint,
    incomeContainer = DarkEmeraldContainer,
    expense = SoftCoralDark,
    expenseContainer = DarkCoralContainer,
    gold = LuminousGold,
    goldContainer = DarkGoldContainer,
    heroStart = Color(0xFF104839),
    heroEnd = Color(0xFF07281F),
    onHero = IvoryInk,
    onHeroMuted = Color(0xFFAAD7C7),
    heroIncomeTint = Color(0xFF7BE8C2),
    heroExpenseTint = Color(0xFFFFB4A9),
    bannerScrimTop = Color(0x77051D16),
    bannerScrimBottom = Color(0xDD051D16),
    bannerAccent = LuminousGold,
    cardBorder = PineOutline,
)

private val LedgerlyLightColorScheme = lightColorScheme(
    primary = ForestEmerald,
    onPrimary = Color.White,
    primaryContainer = SoftMintContainer,
    onPrimaryContainer = OnSoftMintContainer,
    secondary = BurnishedGold,
    onSecondary = Color.White,
    secondaryContainer = WarmGoldContainer,
    onSecondaryContainer = OnWarmGoldContainer,
    tertiary = SlateTeal,
    onTertiary = Color.White,
    tertiaryContainer = MistTealContainer,
    onTertiaryContainer = OnMistTealContainer,
    background = AlabasterCanvas,
    onBackground = CrispInk,
    surface = WarmPaper,
    onSurface = CrispInk,
    surfaceVariant = SoftStoneSurface,
    onSurfaceVariant = MutedSageInk,
    surfaceContainerLowest = WarmPaper,
    surfaceContainerLow = Color(0xFFFAF9F5),
    surfaceContainer = Color(0xFFF1EFE8),
    surfaceContainerHigh = SoftStoneSurface,
    surfaceContainerHighest = Color(0xFFE4E1D7),
    outline = SubtleStoneOutline,
    outlineVariant = Color(0xFFE4E2D9),
    error = CoralExpense,
    onError = Color.White,
    errorContainer = SoftCoralContainer,
    onErrorContainer = OnSoftCoralContainer,
)

private val LedgerlyDarkColorScheme = darkColorScheme(
    primary = LuminousMint,
    onPrimary = OnLuminousMint,
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = OnDarkEmeraldContainer,
    secondary = LuminousGold,
    onSecondary = OnLuminousGold,
    secondaryContainer = DarkGoldContainer,
    onSecondaryContainer = OnDarkGoldContainer,
    tertiary = Color(0xFF7BC8D9),
    onTertiary = Color(0xFF003640),
    tertiaryContainer = Color(0xFF144D5A),
    onTertiaryContainer = Color(0xFFC5EFF9),
    background = ObsidianForest,
    onBackground = IvoryInk,
    surface = DeepPineSurface,
    onSurface = IvoryInk,
    surfaceVariant = ElevatedPineCard,
    onSurfaceVariant = MutedMintInk,
    surfaceContainerLowest = Color(0xFF09100E),
    surfaceContainerLow = DeepPineSurface,
    surfaceContainer = ElevatedPineCard,
    surfaceContainerHigh = Color(0xFF22352F),
    surfaceContainerHighest = Color(0xFF2B413A),
    outline = PineOutline,
    outlineVariant = Color(0xFF22342E),
    error = SoftCoralDark,
    onError = OnSoftCoralDark,
    errorContainer = DarkCoralContainer,
    onErrorContainer = OnDarkCoralContainer,
)

val LedgerlyShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun LedgerlyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> LedgerlyDarkColorScheme
        else -> LedgerlyLightColorScheme
    }
    val extendedColors = if (darkTheme) DarkLedgerlyExtended else LightLedgerlyExtended

    CompositionLocalProvider(LocalLedgerlyColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LedgerlyTypography,
            shapes = LedgerlyShapes,
            content = content,
        )
    }
}

object LedgerlyThemeTokens {
    val colors: LedgerlyColors
        @Composable
        get() = LocalLedgerlyColors.current
}
