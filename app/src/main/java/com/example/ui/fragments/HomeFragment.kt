package com.example.ui.fragments

import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.adkit.AdKit
import com.adkit.attach
import com.example.R
import com.example.ads.AdRemoteConfig
import com.example.ads.Placements
import com.example.analytics.AppAnalytics
import com.example.calculation.HijriCalendarHelper
import com.example.calculation.PrayerCalculator
import com.example.databinding.FragmentHomeBinding
import com.example.databinding.ItemPrayerRowBinding
import com.example.model.PrayerNotificationMode
import com.example.model.PrayerTimeItem
import com.example.model.PrayerType
import com.example.ui.activities.PremiumActivity
import com.example.ui.customviews.ShimmerDrawable
import com.example.ui.navigation.navigateWithSlide
import com.example.viewmodel.SakinahViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Calendar

class HomeFragment : BaseFragment<FragmentHomeBinding>(FragmentHomeBinding::inflate) {

    override val analyticsScreenName: String = "home"
    private val viewModel: SakinahViewModel by activityViewModels()
    private var currentActivePrayerType: PrayerType? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        applyShimmerEffect(binding.btnOpenPremium)
//        applyShimmerEffectOnTime(binding.pillHeroCountdown)
        binding.adsFramelayout.attach(viewLifecycleOwner, Placements.dashboardBanner)
//        AdKit.interstitials.preload(Placements.mainInter)
        setupClickListeners()
        observeViewModel()
    }

    private fun applyShimmerEffect(view: View) {

        val shimmerDrawable = ShimmerDrawable()

        view.doOnLayout {

            // IMPORTANT:
            // Give the drawable the actual size of the view.
            shimmerDrawable.setBounds(
                0,
                0,
                view.width,
                view.height
            )

            view.overlay.add(shimmerDrawable)

            val animator = ValueAnimator.ofFloat(0f, 1f).apply {

                duration = 1600L

                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.RESTART

                interpolator = LinearInterpolator()

                addUpdateListener { animation ->

                    val progress = animation.animatedValue as Float

                    shimmerDrawable.setProgress(progress)
                }
            }

            animator.start()

            view.addOnAttachStateChangeListener(
                object : View.OnAttachStateChangeListener {

                    override fun onViewAttachedToWindow(v: View) {
                        if (!animator.isRunning) {
                            animator.start()
                        }
                    }

                    override fun onViewDetachedFromWindow(v: View) {
                        animator.cancel()
                        view.overlay.remove(shimmerDrawable)
                    }
                }
            )
        }
    }

    private fun applyShimmerEffectOnTime(view: View) {

        val shimmerDrawable = ShimmerDrawable()

        view.doOnLayout {

            // IMPORTANT:
            // Give the drawable the actual size of the view.
            shimmerDrawable.setBounds(
                0,
                0,
                view.width,
                view.height,
            )

            view.overlay.add(shimmerDrawable)

            val animator = ValueAnimator.ofFloat(0f, 1f).apply {

                duration = 2600L

                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.RESTART

                interpolator = LinearInterpolator()

                addUpdateListener { animation ->

                    val progress = animation.animatedValue as Float

                    shimmerDrawable.setProgress(progress)
                }
            }

            animator.start()

            view.addOnAttachStateChangeListener(
                object : View.OnAttachStateChangeListener {

                    override fun onViewAttachedToWindow(v: View) {
                        if (!animator.isRunning) {
                            animator.start()
                        }
                    }

                    override fun onViewDetachedFromWindow(v: View) {
                        animator.cancel()
                        view.overlay.remove(shimmerDrawable)
                    }
                }
            )
        }
    }

    private fun setupClickListeners() {
        binding.layoutLocationSelector.setOnClickListener {
            AppAnalytics.logClick(requireContext(), "home_location")
            findNavController().navigateWithSlide(R.id.citySelectFragment)
        }

        parentFragmentManager.setFragmentResultListener(
            CitySelectFragment.REQUEST_KEY_CITY_SELECTION,
            viewLifecycleOwner
        ) { _, _ ->
            // Location update is already published to viewModel.uiState
        }





        binding.btnOpenPremium.setOnClickListener {
            AppAnalytics.logClick(requireContext(), "home_premium")
            startActivity(Intent(requireContext(), PremiumActivity::class.java))
        }

        binding.btnOpenAppSettings.setOnClickListener {
            AppAnalytics.logClick(requireContext(), "home_setting")
            findNavController().navigateWithSlide(R.id.appSettingsFragment)
        }

        binding.btnHeroPrayerTimes.setOnClickListener {
            AppAnalytics.logClick(requireContext(), "prayer_times")
            navigateWithMainInter(R.id.prayerSettingsFragment)
        }


        binding.cardUtilAllahNames.setOnClickListener {
            AppAnalytics.logClick(requireContext(), "allah_names")
            navigateWithMainInter(R.id.allahNamesFragment)
        }

        binding.cardUtilTasbeeh.setOnClickListener {
            AppAnalytics.logClick(requireContext(), "tasbeeh")
            navigateWithMainInter(R.id.tasbeehFragment)
        }

        binding.cardUtilQibla.setOnClickListener {
            AppAnalytics.logClick(requireContext(), "qibla_direction")
            navigateWithMainInter(R.id.qiblaFragment)
        }

        binding.cardUtilDuas.setOnClickListener {
            AppAnalytics.logClick(requireContext(), "daily_duas")
            navigateWithMainInter(R.id.duaCategoriesFragment)
        }

        binding.cardUtilLiveMakkah.setOnClickListener {
            AppAnalytics.logClick(requireContext(), "live_makkah")
            navigateWithMainInter(R.id.liveMakkahFragment)
        }

        binding.cardUtilLiveMadinah.setOnClickListener {
            AppAnalytics.logClick(requireContext(), "live_madinah")
            navigateWithMainInter(R.id.liveMadinahFragment)
        }

    }

    private fun navigateWithMainInter(destinationId: Int) {
        if (AdKit.config.flags.bool(AdRemoteConfig.IS_INTER_ENABLE, true)) {
            AdKit.interstitials.showOnAction(requireActivity(), Placements.mainInter,{}) {
                if (isAdded) findNavController().navigateWithSlide(destinationId)
            }
        } else {
            findNavController().navigateWithSlide(destinationId)
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.uiState.collectLatest { state ->
                binding.tvLocationCity.text =
                    "${state.selectedCity.name}, ${state.selectedCity.country}"
                binding.tvLocationCountry.text = getString(R.string.aladhan_api_source, state.selectedCity.country)

                val cal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, state.selectedCalendarDateYear)
                    set(Calendar.MONTH, state.selectedCalendarDateMonth - 1)
                    set(Calendar.DAY_OF_MONTH, state.selectedCalendarDateDay)
                }
                val hijri = HijriCalendarHelper.getHijriDate(cal)
                binding.tvHijriDate.text = hijri.formatted(state.selectedLanguage)
                binding.tvGregorianDate.text =
                    HijriCalendarHelper.formatGregorianDate(cal, state.selectedLanguage)

                binding.tvCardTasbeehSubtitle.text = getString(R.string.tasbeeh_subtitle)
                binding.tvCardQiblaSubtitle.text = getString(R.string.qibla_subtitle)

            }
        }



        viewModel.isApiLoadingLiveData.observe(viewLifecycleOwner) { loading ->
            binding.pbApiLoading.visibility = if (loading) View.VISIBLE else View.GONE
        }

        viewModel.scheduleLiveData.observe(viewLifecycleOwner) { schedule ->
            renderSchedule(schedule)
        }
    }

    private fun renderSchedule(schedule: PrayerCalculator.DailyPrayerSchedule) {
        val current = schedule.currentPrayer
        val next = schedule.nextPrayer

        val activePrayer = current ?: next
        val isCurrent = current != null
        currentActivePrayerType = if (isCurrent) activePrayer.type else null

        binding.tvHeroLabel.text = if (isCurrent) {
            getString(R.string.current_prayer)
        } else {
            getString(R.string.upcoming_prayer)
        }
        binding.dotHeroStatus.setBackgroundResource(
            if (isCurrent) R.drawable.bg_dot_active else R.drawable.bg_dot_inactive
        )

//    binding.tvHeroArabic.text = activePrayer.type.arabicName
        binding.tvHeroTime.text = activePrayer.type.getName(requireContext())
        binding.tvHeroInterval.text = if (isCurrent) {
            getString(R.string.started_time_format, activePrayer.timeFormatted)
        } else {
            getString(R.string.starts_time_format, activePrayer.timeFormatted)
        }
        binding.tvHeroIntervalEnd.text = getString(R.string.ends_time_format, activePrayer.endFormatted)

        val rawRemaining = activePrayer.remainingTimeFormatted
        val cleanRemaining = rawRemaining
            .replace("Ends in ", "")
            .replace("In ", "")
            .trim()
        binding.tvHeroCountdown.text =
            if (cleanRemaining.isNotEmpty()) cleanRemaining else rawRemaining
        binding.tvHeroCountdownLabel.text = getString(R.string.remaining)




        updateHeroPrayerItems(schedule, current?.type)
    }

    private fun updateHeroPrayerItems(
        schedule: PrayerCalculator.DailyPrayerSchedule,
        currentPrayerType: PrayerType?
    ) {
        updatePrayerItem(
            binding.layoutPrayerFajr,
            binding.tvPrayerNameFajr,
            binding.tvPrayerTimeFajr,
            binding.img1,
            schedule.fajr,
            currentPrayerType == PrayerType.FAJR
        )
        updatePrayerItem(
            binding.layoutPrayerDhuhr,
            binding.tvPrayerNameDhuhr,
            binding.tvPrayerTimeDhuhr,
            binding.img2,
            schedule.dhuhr,
            currentPrayerType == PrayerType.DHUHR
        )
        updatePrayerItem(
            binding.layoutPrayerAsr,
            binding.tvPrayerNameAsr,
            binding.tvPrayerTimeAsr,
            binding.img3,
            schedule.asr,
            currentPrayerType == PrayerType.ASR
        )
        updatePrayerItem(
            binding.layoutPrayerMaghrib,
            binding.tvPrayerNameMaghrib,
            binding.tvPrayerTimeMaghrib,
            binding.img4,
            schedule.maghrib,
            currentPrayerType == PrayerType.MAGHRIB
        )
        updatePrayerItem(
            binding.layoutPrayerIsha,
            binding.tvPrayerNameIsha,
            binding.tvPrayerTimeIsha,
            binding.img5,
            schedule.isha,
            currentPrayerType == PrayerType.ISHA
        )
    }

    private fun updatePrayerItem(
        container: View,
        tvName: TextView,
        tvTime: TextView,
        dot: com.example.waveview.WaveView,
        item: PrayerTimeItem,
        isCurrent: Boolean
    ) {
        val context = container.context
        tvTime.text = item.timeFormatted
        if (isCurrent) {
            container.setBackgroundResource(R.drawable.bg_hero_prayer_item_active)
            tvName.setTextColor(ContextCompat.getColor(context, R.color.hero_pill_text))
            tvTime.setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            dot.setImageResource(R.drawable.bg_prayer_line_active)
            dot.setWaveColor(ContextCompat.getColor(context, R.color.pro_badge_gold))
            dot.startWaveAnimation()
        } else {
            container.background = null
            tvName.setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
            tvTime.setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
            dot.setImageResource(R.drawable.bg_prayer_line_inactive)
            dot.stopWaveAnimation()
        }
    }
}
