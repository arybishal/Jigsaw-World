package com.jigsawworld.app.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.jigsawworld.app.R

/**
 * Bottom navigation destinations from UI_DESIGN.md section 4.
 * Settings is not a tab. It is reached from the Home top bar.
 *
 * Icons come from the owner-provided 3D asset pack (see ASSET_MANIFEST.md).
 */
enum class TopLevelDestination(
    val route: String,
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
) {
    Home("home", R.string.nav_home, R.drawable.ic_3d_home),
    Collections("collections", R.string.nav_collections, R.drawable.ic_3d_levels),
    MyPhotos("my_photos", R.string.nav_my_photos, R.drawable.ic_3d_photo),
    Gallery("gallery", R.string.nav_gallery, R.drawable.ic_3d_star),
    Achievements("achievements", R.string.nav_achievements, R.drawable.ic_3d_trophy),
}
