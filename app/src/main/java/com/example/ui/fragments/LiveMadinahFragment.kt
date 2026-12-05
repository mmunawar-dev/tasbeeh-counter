package com.example.ui.fragments

import com.example.R

class LiveMadinahFragment : BaseLiveStreamFragment() {
    override val analyticsScreenName    = "live_madinah"
    override val streamTitleRes       = R.string.live_madinah
    override val streamArabicTitleRes = R.string.live_madinah_arabic_title
    override val locationNameRes      = R.string.masjid_nabawi
    override val channelNameRes       = R.string.saudi_sunnah_tv
    override val streamDescRes        = R.string.madinah_stream_desc
    override val youtubeUrl           = "https://www.youtube.com/@saudisunnahtv/live"
    override val youtubeChannelId     = "UCROKYPep-UuODNwyipe6JMw"
    override val isMakkah             = false
}
