package com.itayvak.iknowwhy.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import com.itayvak.iknowwhy.R

private val provider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

private val googleSans = GoogleFont("Google Sans")

/**
 * Google Sans, fetched once by Google Play services and shared between apps. Falls back to the
 * system font (Roboto) if it can't be downloaded.
 */
val GoogleSansFamily = FontFamily(
    Font(googleFont = googleSans, fontProvider = provider, weight = FontWeight.Normal),
    Font(googleFont = googleSans, fontProvider = provider, weight = FontWeight.Medium),
    Font(googleFont = googleSans, fontProvider = provider, weight = FontWeight.SemiBold),
    Font(googleFont = googleSans, fontProvider = provider, weight = FontWeight.Bold)
)

private val Default = Typography()

private fun TextStyle.googleSans() = copy(fontFamily = GoogleSansFamily)

/** Material 3's type scale, with every style set in Google Sans. */
val Typography = Typography(
    displayLarge = Default.displayLarge.googleSans(),
    displayMedium = Default.displayMedium.googleSans(),
    displaySmall = Default.displaySmall.googleSans(),
    headlineLarge = Default.headlineLarge.googleSans(),
    headlineMedium = Default.headlineMedium.googleSans(),
    headlineSmall = Default.headlineSmall.googleSans(),
    titleLarge = Default.titleLarge.googleSans(),
    titleMedium = Default.titleMedium.googleSans(),
    titleSmall = Default.titleSmall.googleSans(),
    bodyLarge = Default.bodyLarge.googleSans(),
    bodyMedium = Default.bodyMedium.googleSans(),
    bodySmall = Default.bodySmall.googleSans(),
    labelLarge = Default.labelLarge.googleSans(),
    labelMedium = Default.labelMedium.googleSans(),
    labelSmall = Default.labelSmall.googleSans()
)
