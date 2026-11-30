package app.overfit.ui.components

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * True while the in-app AI (Coach tab, coach icon, credit, own key, AI chat connections) is shown. Since 30.11. it is
 * hidden (Fabian: "keine KI-API-Anbindung, sondern nur kopieren"): the code stays and comes back with
 * [app.overfit.ui.AppDependencies.aiFeatures] = true. Screens that only need to know it (onboarding steps, tab bar)
 * read it here.
 */
val LocalAiFeatures = staticCompositionLocalOf { false }
