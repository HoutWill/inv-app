package com.example.inventoryapp.core.theme
import androidx.compose.ui.graphics.Color

// Core Brand Design System Colors (Purple / Violet palette)
val AppPrimary = Color(0xFF7871F8)              // Primary (Main signature purple/violet)
val AppPrimaryLight = Color(0xFFC9C6FC)         // Primary light (Lavender accent)
val AppPrimaryContainer = Color(0xFFF2F1FE)     // Soft pastel lavender container
val AppGradientStart = Color(0xFF7871F8)        // Hero gradient start
val AppGradientEnd = Color(0xFFD6A5FD)          // Hero gradient end (pink/lilac)
val AppSecondaryLight = Color(0xFFEFDBFE)       // Secondary lavender tint

// Dark & Light Mode Theme Foundations
val AppDarkBackground = Color(0xFF131537)       // Deep midnight indigo background
val AppDarkSurface = Color(0xFF1E214D)          // Dark surface card
val AppDarkCard = Color(0xFF26295C)             // Dark mode card border / secondary surface
val AppDarkOutline = Color(0xFF343664)          // Dark outline / divider
val AppLightBackground = Color(0xFFF6F7F8)      // Neutral light mode background
val AppLightSurface = Color(0xFFFFFFFF)         // Pure white card surface
val AppLightOutline = Color(0xFFE8E9F3)         // Light border outline

// Semantic Accents
val AppCyanBadge = Color(0xFF67E8F9)            // Cyan for "New" badges
val AppCyanBg = Color(0xFF0E3A4A)               // Cyan badge bg
val AppEmerald = Color(0xFF10B981)              // Healthy Stock / Success
val AppAmber = Color(0xFFF59E0B)                // Low Stock Warning
val AppRose = Color(0xFFEF4444)                 // Alert / Shrinkage / Delete
val AppTextPrimaryLight = Color(0xFF1A1C3D)     // Deep text for light mode
val AppTextSecondaryLight = Color(0xFF71749E)   // Muted slate text light
val AppTextPrimaryDark = Color(0xFFF8FAFC)      // Crisp text for dark mode
val AppTextSecondaryDark = Color(0xFFA5A9D6)    // Soft lavender-slate text dark

// Purple Material 3 Design System (No Black Buttons)
val M3PrimaryPurple = Color(0xFF6C63FF)         // Primary CTAs, active tabs, selected chips
val M3PrimaryPurpleHover = Color(0xFF5B52E8)    // Pressed/hover purple
val M3SecondaryBlue = Color(0xFF7C3AED)         // Secondary violet (links, PO numbers, tonal actions)
val M3SecondaryBlueHover = Color(0xFF6D28D9)    // Pressed/hover violet
val M3TonalBlueSurface = Color(0xFFF2F1FE)      // Tonal lavender fill
val M3TonalBlueSurfaceAlt = Color(0xFFF7F5FF)   // Subtle tonal lavender surface
val M3BgLight = Color(0xFFFAFBFF)               // App background light
val M3BgLightAlt = Color(0xFFF6F7FB)            // Secondary light background
val M3CardBorder = Color(0xFFE4E7F2)            // Hairline card border
val M3DragHandle = Color(0xFFD2D6E8)            // Bottom sheet drag handle
val M3TextPrimary = Color(0xFF1E2235)           // Primary text
val M3TextMuted = Color(0xFF7A829D)             // Muted text

// Status Pill Tokens
val M3StatusPendingFg = Color(0xFFB54708)
val M3StatusPendingBg = Color(0xFFFEF0C7)
val M3StatusConfirmedFg = Color(0xFF6C63FF)
val M3StatusConfirmedBg = Color(0xFFEEF0FF)
val M3StatusTransitFg = Color(0xFF7C3AED)
val M3StatusTransitBg = Color(0xFFF3E8FF)
val M3StatusDoneFg = Color(0xFF2B5B44)
val M3StatusDoneBg = Color(0xFFE6EFE9)
val M3StatusErrorFg = Color(0xFFB42318)
val M3StatusErrorBg = Color(0xFFFEE4E2)

// Legacy mappings for backwards-compatibility
val BluePrimary = AppPrimary
val BluePrimaryDark = Color(0xFF635BFF)
val BlueSecondary = AppGradientEnd
val BlueLight = AppPrimaryLight
val BlueContainer = AppPrimaryContainer
val BlueContainerDark = AppDarkCard
val EmeraldStock = AppEmerald
val AmberWarning = AppAmber
val RoseCritical = AppRose
val PureWhite = AppLightSurface
val SlateBackgroundLight = AppLightBackground
val SlateSurfaceLight = AppLightSurface
val SlateSurfaceVariantLight = AppPrimaryContainer
val SlateBorderLight = AppLightOutline
val SlateTextPrimary = AppTextPrimaryLight
val SlateTextSecondary = AppTextSecondaryLight
val NavyBackgroundDark = AppDarkBackground
val NavySurfaceDark = AppDarkSurface
val NavySurfaceVariantDark = AppDarkCard
val NavyBorderDark = AppDarkOutline
val NavyTextPrimary = AppTextPrimaryDark
val NavyTextSecondary = AppTextSecondaryDark
