package com.example.model

import android.content.Context
import androidx.annotation.StringRes
import com.example.R

enum class PrayerType(
  val englishName: String,
  val arabicName: String,
  val isObligatory: Boolean,
  @StringRes val nameRes: Int
) {
  FAJR("Fajr", "الفجر", true, R.string.prayer_fajr),
  SUNRISE("Sunrise", "الشروق", false, R.string.prayer_sunrise),
  DHUHR("Dhuhr", "الظهر", true, R.string.prayer_dhuhr),
  ASR("Asr", "العصر", true, R.string.prayer_asr),
  MAGHRIB("Maghrib", "المغرب", true, R.string.prayer_maghrib),
  ISHA("Isha", "العشاء", true, R.string.prayer_isha);

  fun getName(context: Context): String = context.getString(nameRes)

  val iconRes: Int
    get() = when (this) {
      FAJR -> com.example.R.drawable.ic_prayer_fajr
      SUNRISE -> com.example.R.drawable.ic_prayer_sunrise
      DHUHR -> com.example.R.drawable.ic_prayer_dhuhr
      ASR -> com.example.R.drawable.ic_prayer_asr
      MAGHRIB -> com.example.R.drawable.ic_prayer_maghrib
      ISHA -> com.example.R.drawable.ic_prayer_isha
    }
}
