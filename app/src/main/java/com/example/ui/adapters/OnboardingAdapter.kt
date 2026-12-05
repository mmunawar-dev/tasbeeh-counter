package com.example.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.recyclerview.widget.RecyclerView
import com.example.R
import com.example.databinding.ItemOnboardingPageBinding

data class OnboardingItem(
  val imageRes: Int,

  @StringRes val descriptionRes: Int,
  @StringRes val subtitlePillRes: Int
)

class OnboardingAdapter : RecyclerView.Adapter<OnboardingAdapter.OnboardingViewHolder>() {

  val pages = listOf(
    OnboardingItem(
      imageRes = R.drawable.img_prayer_real_1791484687970,
      descriptionRes = R.string.onboarding_desc_1,
      subtitlePillRes = R.string.onboarding_title_1_tag
    ),
    OnboardingItem(
      imageRes = R.drawable.img_tasbeeh_real_1791484707858,
      descriptionRes = R.string.onboarding_desc_2,
      subtitlePillRes = R.string.onboarding_title_2_tag
    ),
    OnboardingItem(
      imageRes = R.drawable.img_qibla_real_1791484726025,
      descriptionRes = R.string.onboarding_desc_3,
      subtitlePillRes = R.string.onboarding_title_3_tag
    )
  )

  override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OnboardingViewHolder {
    val binding = ItemOnboardingPageBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    return OnboardingViewHolder(binding)
  }

  override fun onBindViewHolder(holder: OnboardingViewHolder, position: Int) {
    holder.bind(pages[position])
  }

  override fun getItemCount(): Int = pages.size

  inner class OnboardingViewHolder(private val binding: ItemOnboardingPageBinding) :
    RecyclerView.ViewHolder(binding.root) {

    fun bind(item: OnboardingItem) {
      val ctx = itemView.context
      binding.ivOnboardingHero.setImageResource(item.imageRes)
      binding.tvOnboardingTitle.text = ctx.getString(item.subtitlePillRes)
      binding.tvOnboardingDesc.text = ctx.getString(item.descriptionRes)
    }
  }
}
