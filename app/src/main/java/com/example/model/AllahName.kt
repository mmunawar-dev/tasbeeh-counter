package com.example.model

import android.content.Context

data class AllahName(
  val number: Int,
  val arabic: String,
  val transliteration: String,
  val meaning: String,
  val explanation: String
) {
  /** Localized transliteration (Latin romanization stays the same across all languages). */
  fun getTransliteration(context: Context): String {
    val resId = context.resources.getIdentifier("name_trans_$number", "string", context.packageName)
    return if (resId != 0) context.getString(resId) else transliteration
  }

  /** Localized meaning — falls back to the hardcoded English meaning. */
  fun getMeaning(context: Context): String {
    val resId = context.resources.getIdentifier("name_meaning_$number", "string", context.packageName)
    return if (resId != 0) context.getString(resId) else meaning
  }

  /** Localized explanation — falls back to the hardcoded English explanation. */
  fun getExplanation(context: Context): String {
    val resId = context.resources.getIdentifier("name_exp_$number", "string", context.packageName)
    return if (resId != 0) context.getString(resId) else explanation
  }

  companion object {
    val NAMES_LIST = listOf(
      AllahName(1,  "الرَّحْمَنُ",                  "Ar-Rahman",           "The Entirely Merciful",        "The One who has plenty of mercy for all creation in this world."),
      AllahName(2,  "الرَّحِيمُ",                   "Ar-Raheem",           "The Especially Merciful",      "The One who bestows abundant and ongoing mercy upon believers."),
      AllahName(3,  "الْمَلِكُ",                    "Al-Malik",            "The King",                     "The Sovereign Owner and Absolute Ruler of all creation and dominion."),
      AllahName(4,  "الْقُدُّوسُ",                  "Al-Quddus",           "The Most Holy",                "The Pure One who is completely free from any imperfection or deficiency."),
      AllahName(5,  "السَّلَامُ",                   "As-Salam",            "The Source of Peace",          "The Giver of peace and safety who is free from all flaws."),
      AllahName(6,  "الْمُؤْمِنُ",                  "Al-Mu'min",           "The Inspirer of Faith",        "The Guarantor of security who fulfills all promises to believers."),
      AllahName(7,  "الْمُهَيْمِنُ",                "Al-Muhaymin",         "The Guardian",                 "The Overseer and Protector who witnesses and preserves all things."),
      AllahName(8,  "الْعَزِيزُ",                   "Al-Aziz",             "The All-Mighty",               "The Invincible One whose might and power cannot be overcome."),
      AllahName(9,  "الْجَبَّارُ",                  "Al-Jabbar",           "The Compeller",                "The Restorer who repairs all broken things and executes His absolute will."),
      AllahName(10, "الْمُتَكَبِّرُ",               "Al-Mutakabbir",       "The Supreme",                  "The One who is truly great and exalted above all creation."),
      AllahName(11, "الْخَالِقُ",                   "Al-Khaliq",           "The Creator",                  "The One who brings everything from non-existence into existence."),
      AllahName(12, "الْبَارِئُ",                   "Al-Bari'",            "The Originator",               "The Maker who creates with perfect proportion without prior model."),
      AllahName(13, "الْمُصَوِّرُ",                 "Al-Musawwir",         "The Fashioner",                "The Designer who gives distinct shape and beauty to every created entity."),
      AllahName(14, "الْغَفَّارُ",                  "Al-Ghaffar",          "The All-Forgiving",            "The One who continually forgives sins and conceals shortcomings."),
      AllahName(15, "الْقَهَّارُ",                  "Al-Qahhar",           "The Subduer",                  "The Master who has complete dominance over all creation."),
      AllahName(16, "الْوَهَّابُ",                  "Al-Wahhab",           "The Bestower",                 "The Giver who continually provides gifts without seeking any return."),
      AllahName(17, "الرَّزَّاقُ",                  "Ar-Razzaq",           "The Provider",                 "The One who provides sustenance for mind, body, and soul."),
      AllahName(18, "الْفَتَّاحُ",                  "Al-Fattah",           "The Opener",                   "The Opener of the gates of mercy, victory, and knowledge."),
      AllahName(19, "الْعَلِيمُ",                   "Al-Alim",             "The All-Knowing",              "The Omniscient whose knowledge encompasses the apparent and hidden."),
      AllahName(20, "الْقَابِضُ",                   "Al-Qabid",            "The Withholder",               "The One who restricts sustenance according to divine wisdom."),
      AllahName(21, "الْبَاسِطُ",                   "Al-Basit",            "The Expander",                 "The One who enlarges and expands hearts and sustenance generously."),
      AllahName(22, "الْخَافِضُ",                   "Al-Khafid",           "The Abaser",                   "The One who humbles oppressors and lowers whoever He wills."),
      AllahName(23, "الرَّافِعُ",                   "Ar-Rafi'",            "The Exalter",                  "The One who elevates believers in dignity, faith, and status."),
      AllahName(24, "الْمُعِزُّ",                   "Al-Mu'izz",           "The Bestower of Honour",       "The Giver of honor and esteem to those who follow righteousness."),
      AllahName(25, "الْمُذِلُّ",                   "Al-Muzill",           "The Humiliator",               "The One who brings disgrace to arrogance and transgression."),
      AllahName(26, "السَّمِيعُ",                   "As-Sami'",            "The All-Hearing",              "The One who hears every sound, prayer, and whispered thought."),
      AllahName(27, "الْبَصِيرُ",                   "Al-Baseer",           "The All-Seeing",               "The One who perceives every hidden movement and secret act."),
      AllahName(28, "الْحَكَمُ",                    "Al-Hakam",            "The Impartial Judge",          "The Ultimate Arbiter whose decree cannot be overruled."),
      AllahName(29, "الْعَدْلُ",                    "Al-Adl",              "The Utterly Just",             "The Embodiment of absolute justice who wrongs no one."),
      AllahName(30, "اللَّطِيفُ",                   "Al-Lateef",           "The Subtle, The Kind",         "The Knower of subtle depths who grants kindness in unseen ways."),
      AllahName(31, "الْخَبِيرُ",                   "Al-Khabeer",          "The All-Aware",                "The One who knows the inner reality and secrets of everything."),
      AllahName(32, "الْحَلِيمُ",                   "Al-Haleem",           "The Most Forbearing",          "The One who does not rush to punish and grants time to repent."),
      AllahName(33, "الْعَظِيمُ",                   "Al-Azeem",            "The Magnificent",              "The Supreme whose greatness is beyond human comprehension."),
      AllahName(34, "الْغَفُورُ",                   "Al-Ghafoor",          "The Forgiving",                "The One whose forgiveness covers the greatest sins of believers."),
      AllahName(35, "الشَّكُورُ",                   "Ash-Shakoor",         "The Most Appreciative",        "The One who rewards abundantly for even the smallest good deeds."),
      AllahName(36, "الْعَلِيُّ",                   "Al-Aliyy",            "The Most High",                "The Exalted above all creation in rank, authority, and status."),
      AllahName(37, "الْكَبِيرُ",                   "Al-Kabeer",           "The Greatest",                 "The Infinitely Great One whose majesty surpasses all imagination."),
      AllahName(38, "الْحَفِيظُ",                   "Al-Hafeez",           "The Preserver",                "The Guardian who protects the universe and records all actions."),
      AllahName(39, "الْمُقِيتُ",                   "Al-Muqeet",           "The Sustainer",                "The One who provides nourishment and strength to all life."),
      AllahName(40, "الْحَسِيبُ",                   "Al-Haseeb",           "The Reckoner",                 "The One who suffices all who rely on Him and takes full account."),
      AllahName(41, "الْجَلِيلُ",                   "Al-Jaleel",           "The Sublime",                  "The Majestic One possessing glorious grandeur, loftiness, and perfection."),
      AllahName(42, "الْكَرِيمُ",                   "Al-Kareem",           "The Generous",                 "The Bountiful who grants boundless blessings without being asked."),
      AllahName(43, "الرَّقِيبُ",                   "Ar-Raqeeb",           "The Watchful",                 "The All-Observing Guardian from whom nothing in heaven or earth is hidden."),
      AllahName(44, "الْمُجِيبُ",                   "Al-Mujeeb",           "The Responsive",               "The Hearer who responds to supplications and prayers of those in need."),
      AllahName(45, "الْوَاسِعُ",                   "Al-Wasi'",            "The All-Encompassing",         "The Infinite One whose mercy, knowledge, and dominion have no limits."),
      AllahName(46, "الْحَكِيمُ",                   "Al-Hakeem",           "The All-Wise",                 "The Possessor of supreme wisdom in every decree and creation."),
      AllahName(47, "الْوَدُودُ",                   "Al-Wadood",           "The Loving",                   "The Affectionate One who loves the righteous and is worthy of all devotion."),
      AllahName(48, "الْمَجِيدُ",                   "Al-Majeed",           "The All-Glorious",             "The Most Venerable whose essence and deeds are full of dignity and splendor."),
      AllahName(49, "الْبَاعِثُ",                   "Al-Ba'ith",           "The Resurrector",              "The One who raises the dead to life on the Day of Resurrection."),
      AllahName(50, "الشَّهِيدُ",                   "Ash-Shaheed",         "The Witness",                  "The Ultimate Witness who observes all occurrences and human deeds."),
      AllahName(51, "الْحَقُّ",                     "Al-Haqq",             "The Truth",                    "The Absolute Reality whose existence is undeniable, eternal, and unchanging."),
      AllahName(52, "الْوَكِيلُ",                   "Al-Wakeel",           "The Trustee",                  "The Dependable Guardian upon whom all creation can place complete trust."),
      AllahName(53, "الْقَوِيُّ",                   "Al-Qawiyy",           "The All-Strong",               "The Possessor of inexhaustible strength that never weakens or fades."),
      AllahName(54, "الْمَتِينُ",                   "Al-Mateen",           "The Firm",                     "The Steadfast whose power is invincible and completely unshakable."),
      AllahName(55, "الْوَلِيُّ",                   "Al-Waliyy",           "The Protecting Friend",        "The Supportive Ally who guards, aids, and guides the believers."),
      AllahName(56, "الْحَمِيدُ",                   "Al-Hameed",           "The Praiseworthy",             "The One who deserves all adoration, gratitude, and praise from every being."),
      AllahName(57, "الْمُحْصِي",                   "Al-Muhsee",           "The Accounter",                "The Knower who numbers and records every detail and action in existence."),
      AllahName(58, "الْمُبْدِئُ",                  "Al-Mubdi'",           "The Originator of Creation",   "The Initiator who created the universe from nothingness without precedent."),
      AllahName(59, "الْمُعِيدُ",                   "Al-Mu'eed",           "The Restorer",                 "The One who restores all creation back to life after its demise."),
      AllahName(60, "الْمُحْيِي",                   "Al-Muhyee",           "The Giver of Life",            "The Creator who grants life, consciousness, and spirit to beings."),
      AllahName(61, "الْمُمِيتُ",                   "Al-Mumeet",           "The Bringer of Death",         "The Creator of death who determines the appointed end of every living soul."),
      AllahName(62, "الْحَيُّ",                     "Al-Hayy",             "The Ever-Living",              "The Eternally Alive who needs no rest and will never perish."),
      AllahName(63, "الْقَيُّومُ",                  "Al-Qayyoom",          "The Self-Subsisting",          "The Sustainer who maintains and upholds the existence of everything."),
      AllahName(64, "الْوَاجِدُ",                   "Al-Wajid",            "The Perceiver",                "The Finder who effortlessly brings about and possesses whatever He desires."),
      AllahName(65, "الْمَاجِدُ",                   "Al-Majid",            "The Illustrious",              "The Noble and Magnificent whose generosity and splendor are limitless."),
      AllahName(66, "الْوَاحِدُ",                   "Al-Wahid",            "The One",                      "The Unique who has no partner, equal, or associate in His attributes."),
      AllahName(67, "الْأَحَدُ",                    "Al-Ahad",             "The Indivisible",              "The Sole Singular Reality without parts, beginning, or end."),
      AllahName(68, "الصَّمَدُ",                    "As-Samad",            "The Eternal Refuge",           "The Self-Sufficient upon whom all creation depends for their every need."),
      AllahName(69, "الْقَادِرُ",                   "Al-Qadir",            "The Capable",                  "The All-Powerful who has the ability to execute anything according to His will."),
      AllahName(70, "الْمُقْتَدِرُ",               "Al-Muqtadir",         "The Determiner",               "The Omnipotent whose supreme authority and power govern every decree."),
      AllahName(71, "الْمُقَدِّمُ",                 "Al-Muqaddim",         "The Expediter",                "The One who brings forward whatever He wills in divine wisdom and timing."),
      AllahName(72, "الْمُؤَخِّرُ",                 "Al-Mu'akhkhir",       "The Delayer",                  "The One who defers and holds back whatever He wills according to justice."),
      AllahName(73, "الْأَوَّلُ",                   "Al-Awwal",            "The First",                    "The Eternal One whose existence preceded all creation and had no beginning."),
      AllahName(74, "الْآخِرُ",                     "Al-Akhir",            "The Last",                     "The Everlasting One whose existence continues forever after all creation ends."),
      AllahName(75, "الظَّاهِرُ",                   "Az-Zahir",            "The Manifest",                 "The Evident whose signs and power are clearly visible throughout the universe."),
      AllahName(76, "الْبَاطِنُ",                   "Al-Batin",            "The Hidden",                   "The Unseen who is veiled from human eyes yet knows the deepest secrets."),
      AllahName(77, "الْوَالِي",                    "Al-Wali",             "The Governor",                 "The Sovereign Ruler who manages and directs the entirety of creation."),
      AllahName(78, "الْمُتَعَالِي",                "Al-Muta'ali",         "The Supremely Exalted",        "The Exalted One elevated far above all human imagination and deficiency."),
      AllahName(79, "الْبَرُّ",                     "Al-Barr",             "The Source of Goodness",       "The Beneficent whose righteousness and bountiful kindness encompass all."),
      AllahName(80, "التَّوَّابُ",                  "At-Tawwab",           "The Ever-Pardoning",           "The One who continually accepts the sincere repentance of returning servants."),
      AllahName(81, "الْمُنْتَقِمُ",                "Al-Muntaqim",         "The Avenger",                  "The Retaliator who justly penalizes unrepentant tyrants and oppressors."),
      AllahName(82, "الْعَفُوُّ",                   "Al-Afuww",            "The Pardoner",                 "The Effacer of sins who completely erases wrongdoings and remits guilt."),
      AllahName(83, "الرَّءُوفُ",                   "Ar-Ra'oof",           "The Most Kind",                "The Compassionate whose tender mercy and pity comfort struggling hearts."),
      AllahName(84, "مَالِكُ الْمُلْكِ",            "Malik-ul-Mulk",       "Master of Dominion",           "The Eternal Owner of all sovereignty, kingdoms, and dominion."),
      AllahName(85, "ذُو الْجَلَالِ وَالْإِكْرَامِ","Dhul-Jalali wal-Ikram","Lord of Glory and Honor",     "The Possessor of majestic awe, supreme reverence, and generous honor."),
      AllahName(86, "الْمُقْسِطُ",                  "Al-Muqsit",           "The Equitable",                "The Impartial Judge who establishes perfect equity and balance."),
      AllahName(87, "الْجَامِعُ",                   "Al-Jami'",            "The Gatherer",                 "The Assembler who gathers all humanity together on the Day of Judgment."),
      AllahName(88, "الْغَنِيُّ",                   "Al-Ghaniyy",          "The Self-Sufficient",          "The Rich who needs nothing while all in the heavens and earth need Him."),
      AllahName(89, "الْمُغْنِي",                   "Al-Mughni",           "The Enricher",                 "The Bestower of wealth, contentment, and satisfaction to whom He pleases."),
      AllahName(90, "الْمَانِعُ",                   "Al-Mani'",            "The Withholder of Harm",       "The Protector who shields from harm and withholds by divine wisdom."),
      AllahName(91, "الضَّارُّ",                    "Ad-Darr",             "The Distressor",               "The One whose wisdom permits hardship and afflictions to purify believers."),
      AllahName(92, "النَّافِعُ",                   "An-Nafi'",            "The Propitious",               "The Creator of all goodness, benefit, and blessings in existence."),
      AllahName(93, "النُّورُ",                     "An-Noor",             "The Light",                    "The Illuminator of the cosmos and the Guide who brings light to hearts."),
      AllahName(94, "الْهَادِي",                    "Al-Hadi",             "The Guide",                    "The Giver of guidance who directs seekers towards the path of truth."),
      AllahName(95, "الْبَدِيعُ",                   "Al-Badi'",            "The Incomparable Originator",  "The Originator of marvelous, unprecedented creations and universal harmony."),
      AllahName(96, "الْبَاقِي",                    "Al-Baqi",             "The Everlasting",              "The Eternal whose existence endures forever after all creation perishes."),
      AllahName(97, "الْوَارِثُ",                   "Al-Warith",           "The Supreme Inheritor",        "The Ultimate Heir to whom all kingdoms return when life ceases."),
      AllahName(98, "الرَّشِيدُ",                   "Ar-Rasheed",          "The Guide to the Right Path",  "The Supreme Guide who directs all affairs with unerring wisdom."),
      AllahName(99, "الصَّبُورُ",                   "As-Saboor",           "The Most Patient",             "The Timeless One who is not hasty and acts in perfect divine patience.")
    )
  }
}
