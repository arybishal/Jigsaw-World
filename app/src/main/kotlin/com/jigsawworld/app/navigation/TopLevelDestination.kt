package com.jigsawworld.app.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.jigsawworld.app.R

/**
 * Bottom navigation destinations from UI_DESIGN.md section 4.
 * Settings is not a tab. It is reached from the Home top bar.
 *
 * Icons are one consistent vector set (ic_nav_*), tinted per state.
 */
enum class TopLevelDestination(
    val route: String,
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
) {
    Home("home", R.string.nav_home, R.drawable.ic_nav_home),
    Collections("collections", R.string.nav_collections, R.drawable.ic_nav_collections),
    MyPhotos("my_photos", R.string.nav_my_photos, R.drawable.ic_nav_photos),
    Gallery("gallery", R.string.nav_gallery, R.drawable.ic_nav_gallery),
    Achievements("achievements", R.string.nav_achievements, R.drawable.ic_nav_trophy),
}
