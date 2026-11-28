package com.example.model

import android.content.Context
import androidx.annotation.StringRes
import com.example.R

data class DhikrPreset(
  val id: String,
  val arabicText: String,
  val transliteration: String,
  val translation: String,
  val targetCount: Int = 33,
  @StringRes val translationRes: Int = 0
) {
  fun getTranslation(context: Context): String =
    if (translationRes != 0) context.getString(translationRes) else translation

  companion object {
    val PRESETS = listOf(
      DhikrPreset(
        id = "subhanallah",
        arabicText = "سُبْحَانَ اللَّهِ",
        transliteration = "SubhanAllah",
        translation = "Glory be to Allah",
        targetCount = 33,
        translationRes = R.string.dhikr_trans_subhanallah
      ),
      DhikrPreset(
        id = "alhamdulillah",
        arabicText = "الْحَمْدُ لِلَّهِ",
        transliteration = "Alhamdulillah",
        translation = "Praise be to Allah",
        targetCount = 33,
        translationRes = R.string.dhikr_trans_alhamdulillah
      ),
      DhikrPreset(
        id = "allahuakbar",
        arabicText = "اللَّهُ أَكْبَرُ",
        transliteration = "Allahu Akbar",
        translation = "Allah is the Greatest",
        targetCount = 34,
        translationRes = R.string.dhikr_trans_allahuakbar
      ),
      DhikrPreset(
        id = "lailahaillallah",
        arabicText = "لَا إِلٰهَ إِلَّا اللَّهُ",
        transliteration = "La ilaha illallah",
        translation = "There is no deity worthy of worship except Allah",
        targetCount = 100,
        translationRes = R.string.dhikr_trans_lailahaillallah
      ),
      DhikrPreset(
        id = "astaghfirullah",
        arabicText = "أَسْتَغْفِرُ اللَّهَ",
        transliteration = "Astaghfirullah",
        translation = "I seek forgiveness from Allah",
        targetCount = 100,
        translationRes = R.string.dhikr_trans_astaghfirullah
      ),
      DhikrPreset(
        id = "subhanallahiwabihamdihi",
        arabicText = "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ",
        transliteration = "SubhanAllahi wa bihamdihi",
        translation = "Glory be to Allah and all praise is due to Him",
        targetCount = 100,
        translationRes = R.string.dhikr_trans_subhanallah_bihamdihi
      ),
      DhikrPreset(
        id = "hawqala",
        arabicText = "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ",
        transliteration = "La hawla wa la quwwata illa billah",
        translation = "There is no power nor strength except by Allah",
        targetCount = 33,
        translationRes = R.string.dhikr_trans_hawqala
      ),
      DhikrPreset(
        id = "salawat",
        arabicText = "اللَّهُمَّ صَلِّ عَلَىٰ مُحَمَّدٍ",
        transliteration = "Allahumma Salli 'ala Muhammad",
        translation = "O Allah, send blessings upon Muhammad",
        targetCount = 100,
        translationRes = R.string.dhikr_trans_salawat
      ),
      DhikrPreset(
        id = "subhanallahiladheem",
        arabicText = "سُبْحَانَ اللَّهِ الْعَظِيمِ",
        transliteration = "SubhanAllahil-'Azeem",
        translation = "Glory be to Allah, the Most Great",
        targetCount = 33,
        translationRes = R.string.dhikr_trans_subhanallahiladheem
      ),
      DhikrPreset(
        id = "hasbunallah",
        arabicText = "حَسْبُنَا اللَّهُ وَنِعْمَ الْوَكِيلُ",
        transliteration = "HasbunAllahu wa Ni'mal Wakeel",
        translation = "Sufficient for us is Allah, and He is the best Disposer of affairs",
        targetCount = 33,
        translationRes = R.string.dhikr_trans_hasbunallah
      )
    )
  }
}
