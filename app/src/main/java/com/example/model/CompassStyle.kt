package com.example.model

import androidx.annotation.StringRes
import com.example.R

enum class CompassStyle(
  val title: String,
  val subtitle: String,
  @StringRes val titleRes: Int = 0
) {
  CLASSIC_GOLD(
    title = "Classic Gold",
    subtitle = "Traditional brass dial with gilded Kaaba needle",
    titleRes = R.string.compass_classic_gold
  ),
  EMERALD_MINIMAL(
    title = "Emerald Modern",
    subtitle = "Sleek minimalist ring with luminous green needle",
    titleRes = R.string.compass_emerald_modern
  ),
  ASTROLABE(
    title = "Islamic Astrolabe",
    subtitle = "Ornamental celestial rose with antique arrow",
    titleRes = R.string.compass_astrolabe
  ),
  KAABA_ARROW(
    title = "Kaaba Falcon Arrow",
    subtitle = "High-visibility 3D directional arrow with Kaaba emblem",
    titleRes = R.string.compass_kaaba_arrow
  ),
  NIGHT_CELESTIAL(
    title = "Midnight Celestial",
    subtitle = "Deep obsidian dial with glowing celestial markers",
    titleRes = R.string.compass_night_celestial
  )
}
