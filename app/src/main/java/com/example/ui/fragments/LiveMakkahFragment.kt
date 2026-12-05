package com.example.ui.fragments

import com.example.R

class LiveMakkahFragment : BaseLiveStreamFragment() {
    override val analyticsScreenName    = "live_makkah"
    override val streamTitleRes      = R.string.live_makkah
    override val streamArabicTitleRes = R.string.live_makkah_arabic_title
    override val locationNameRes     = R.string.masjid_al_haram
    override val channelNameRes      = R.string.saudi_quran_tv
    override val streamDescRes       = R.string.makkah_stream_desc
    override val youtubeUrl          = "https://www.youtube.com/@SaudiQuranTv/live"
    override val youtubeChannelId    = "UCos52azQNBgW63_9uDJoPDA"
    override val isMakkah            = true
}
