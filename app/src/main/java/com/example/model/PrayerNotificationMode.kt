package com.example.model

import android.content.Context
import androidx.annotation.StringRes
import com.example.R

enum class PrayerNotificationMode(
  val label: String,
  @StringRes val labelRes: Int
) {
  SOUND("Alarm / Sound", R.string.notif_mode_sound),
  VIBRATE("Vibrate", R.string.notif_mode_vibrate),
  SILENT("Silent", R.string.notif_mode_silent),
  OFF("Off", R.string.notif_mode_off);

  fun getLabel(context: Context): String = context.getString(labelRes)
}

enum class Madhab(
  val displayName: String,
  val asrShadowFactor: Double,
  val aladhanSchoolId: Int,
  val subtitle: String,
  val description: String,
  @StringRes val displayNameRes: Int,
  @StringRes val subtitleRes: Int,
  @StringRes val descriptionRes: Int
) {
  HANAFI(
    displayName = "Hanafi",
    asrShadowFactor = 2.0,
    aladhanSchoolId = 1,
    subtitle = "Shadow reaches twice object length",
    description = "Asr time begins later when the shadow of an object becomes twice its length plus noon shadow.",
    displayNameRes = R.string.hanafi,
    subtitleRes = R.string.madhab_hanafi_sub,
    descriptionRes = R.string.madhab_hanafi_desc
  ),
  SHAFI_MALIKI_HANBALI(
    displayName = "Shafi'i, Maliki, Hanbali",
    asrShadowFactor = 1.0,
    aladhanSchoolId = 0,
    subtitle = "Standard shadow reaches object length",
    description = "Asr time begins earlier when the shadow of an object equals its length plus noon shadow.",
    displayNameRes = R.string.shafi_i_maliki_hanbali,
    subtitleRes = R.string.madhab_shafi_sub,
    descriptionRes = R.string.madhab_shafi_desc
  );

  fun getDisplayName(context: Context): String = context.getString(displayNameRes)
  fun getSubtitle(context: Context): String = context.getString(subtitleRes)
  fun getDescription(context: Context): String = context.getString(descriptionRes)
}

enum class CalculationMethod(
  val displayName: String,
  val shortName: String,
  val aladhanMethodId: Int,
  val fajrAngle: Double,
  val ishaAngle: Double,
  val isIshaFixedMinutes: Boolean = false,
  val ishaMinutesAfterMaghrib: Int = 0,
  val recommendedRegion: String,
  @StringRes val displayNameRes: Int,
  @StringRes val shortNameRes: Int,
  @StringRes val recommendedRegionRes: Int
) {
  KARACHI(
    displayName = "University of Islamic Sciences, Karachi",
    shortName = "Karachi",
    aladhanMethodId = 1,
    fajrAngle = 18.0,
    ishaAngle = 18.0,
    recommendedRegion = "Pakistan, India, Bangladesh, Afghanistan",
    displayNameRes = R.string.calc_karachi_name,
    shortNameRes = R.string.calc_karachi_short,
    recommendedRegionRes = R.string.calc_karachi_region
  ),
  UMM_AL_QURA(
    displayName = "Umm al-Qura University, Makkah",
    shortName = "Umm al-Qura",
    aladhanMethodId = 4,
    fajrAngle = 18.5,
    ishaAngle = 0.0,
    isIshaFixedMinutes = true,
    ishaMinutesAfterMaghrib = 90,
    recommendedRegion = "Saudi Arabia, Arabian Peninsula",
    displayNameRes = R.string.calc_umm_al_qura_name,
    shortNameRes = R.string.calc_umm_al_qura_short,
    recommendedRegionRes = R.string.calc_umm_al_qura_region
  ),
  MWL(
    displayName = "Muslim World League",
    shortName = "MWL",
    aladhanMethodId = 3,
    fajrAngle = 18.0,
    ishaAngle = 17.0,
    recommendedRegion = "Europe, Far East, parts of USA",
    displayNameRes = R.string.calc_mwl_name,
    shortNameRes = R.string.calc_mwl_short,
    recommendedRegionRes = R.string.calc_mwl_region
  ),
  EGYPT(
    displayName = "Egyptian General Authority of Survey",
    shortName = "Egyptian Survey",
    aladhanMethodId = 5,
    fajrAngle = 19.5,
    ishaAngle = 17.5,
    recommendedRegion = "Egypt, Africa, Syria, Lebanon",
    displayNameRes = R.string.calc_egypt_name,
    shortNameRes = R.string.calc_egypt_short,
    recommendedRegionRes = R.string.calc_egypt_region
  ),
  ISNA(
    displayName = "Islamic Society of North America",
    shortName = "ISNA",
    aladhanMethodId = 2,
    fajrAngle = 15.0,
    ishaAngle = 15.0,
    recommendedRegion = "North America (USA & Canada)",
    displayNameRes = R.string.calc_isna_name,
    shortNameRes = R.string.calc_isna_short,
    recommendedRegionRes = R.string.calc_isna_region
  ),
  DUBAI(
    displayName = "Gulf / Dubai Awqaf",
    shortName = "Dubai Awqaf",
    aladhanMethodId = 16,
    fajrAngle = 18.2,
    ishaAngle = 18.2,
    recommendedRegion = "UAE, Gulf Countries",
    displayNameRes = R.string.calc_dubai_name,
    shortNameRes = R.string.calc_dubai_short,
    recommendedRegionRes = R.string.calc_dubai_region
  );

  fun getDisplayName(context: Context): String = context.getString(displayNameRes)
  fun getShortName(context: Context): String = context.getString(shortNameRes)
  fun getRecommendedRegion(context: Context): String = context.getString(recommendedRegionRes)
}
