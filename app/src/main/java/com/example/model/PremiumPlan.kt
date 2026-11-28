package com.example.model

import android.content.Context
import androidx.annotation.StringRes
import com.example.R

enum class PremiumPlan(
  val title: String,
  val priceFormatted: String,
  val billingPeriod: String,
  val badge: String?,
  val description: String,
  val isPopular: Boolean,
  @StringRes val titleRes: Int,
  @StringRes val descriptionRes: Int
) {
  WEEKLY(
    title = "Weekly Premium",
    priceFormatted = "Rs 820.00",
    billingPeriod = "/Week",
    badge = "3 Day Free Trial",
    description = "Billed weekly. Cancel anytime.",
    isPopular = false,
    titleRes = R.string.monthly_plan,
    descriptionRes = R.string.billed_monthly_desc
  ),
  YEARLY(
    title = "Yearly Premium",
    priceFormatted = "Rs 5,600.00",
    billingPeriod = "/Year",
    badge = "Best Value",
    description = "(~Rs467 per month). 3 Day Free Trial included.",
    isPopular = true,
    titleRes = R.string.annual_plan,
    descriptionRes = R.string.annual_trial_desc
  ),
  LIFETIME(
    title = "Lifetime",
    priceFormatted = "Rs 12,000.00",
    billingPeriod = "one-time",
    badge = "Lifetime Access",
    description = "Pay once, cherish forever.",
    isPopular = false,
    titleRes = R.string.lifetime_plan_title,
    descriptionRes = R.string.lifetime_desc
  );

  fun getTitle(context: Context): String = context.getString(titleRes)
  fun getDescription(context: Context): String = context.getString(descriptionRes)
}
