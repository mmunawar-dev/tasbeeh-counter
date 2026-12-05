package com.example.ui.adapters

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.RecyclerView
import com.adkit.attach
import com.example.R
import com.example.ads.Placements
import com.example.databinding.ItemDuaAdBannerBinding
import com.example.databinding.ItemDuaCategoryBinding
import com.example.databinding.ItemDuaListEntryBinding
import com.example.model.DuaCategory
import com.example.model.DuaItem
import com.example.service.MyPreferences

class DuaCategoriesAdapter(
  private val categories: List<DuaCategory>,
  private val lifecycleOwner: LifecycleOwner? = null,
  private val onSelectCategory: (DuaCategory) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

  companion object {
    private const val VIEW_TYPE_CATEGORY = 0
    private const val VIEW_TYPE_AD = 1
    private const val AD_POSITION = 2 // After 2 items
  }

  private val hasAd: Boolean get() = lifecycleOwner != null && categories.size >= AD_POSITION

  override fun getItemViewType(position: Int): Int =
    if (hasAd && position == AD_POSITION) VIEW_TYPE_AD else VIEW_TYPE_CATEGORY

  override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
    val inflater = LayoutInflater.from(parent.context)
    return if (viewType == VIEW_TYPE_AD) {
      AdBannerViewHolder(ItemDuaAdBannerBinding.inflate(inflater, parent, false))
    } else {
      CategoryViewHolder(ItemDuaCategoryBinding.inflate(inflater, parent, false))
    }
  }

  override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
    if (holder is AdBannerViewHolder) {
      lifecycleOwner?.let { owner ->
        holder.bind(owner)
      }
    } else if (holder is CategoryViewHolder) {
      val categoryIndex = if (hasAd && position > AD_POSITION) position - 1 else position
      holder.bind(categories[categoryIndex])
    }
  }

  override fun getItemCount(): Int = categories.size + if (hasAd) 1 else 0

  inner class AdBannerViewHolder(private val binding: ItemDuaAdBannerBinding) :
    RecyclerView.ViewHolder(binding.root) {
    fun bind(owner: LifecycleOwner) {
      binding.adSlotDuaInline.attach(owner, Placements.duaBanner, instance = "dua_categories")
    }
  }

  inner class CategoryViewHolder(private val binding: ItemDuaCategoryBinding) : RecyclerView.ViewHolder(binding.root) {
    fun bind(category: DuaCategory) {
      val ctx = itemView.context
      binding.tvDuaCatTitle.text = category.getTitle(ctx)
      val count = category.count
      binding.tvDuaCatCount.text = if (count == 1) ctx.getString(R.string.dua_count_single) else ctx.getString(R.string.duas_count_format, count)
      binding.tvDuaCatArabic.text = category.arabicTitle
      binding.tvDuaCatDesc.text = category.getDescription(ctx)

      itemView.setOnClickListener {
        onSelectCategory(category)
      }
    }
  }
}

class DuaListAdapter(
  private val duas: List<DuaItem>,
  private val onSelectDua: ((DuaItem) -> Unit)? = null
) : RecyclerView.Adapter<DuaListAdapter.DuaViewHolder>() {

  override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DuaViewHolder {
    val binding = ItemDuaListEntryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    return DuaViewHolder(binding)
  }

  override fun onBindViewHolder(holder: DuaViewHolder, position: Int) {
    holder.bind(duas[position], position)
  }

  override fun getItemCount(): Int = duas.size

  inner class DuaViewHolder(private val binding: ItemDuaListEntryBinding) : RecyclerView.ViewHolder(binding.root) {
    fun bind(dua: DuaItem, position: Int) {
      val context = itemView.context

      // Sequential Numbering: "1.", "2.", "3."
      binding.tvDuaNumber.text = "${position + 1}."

      // Full Arabic Text
      binding.tvDuaEntryArabic.text = dua.arabic

      // Translation in signature emerald green
      binding.tvDuaEntryTranslation.text = dua.getTranslation(context)

      // Reference in signature golden amber
      binding.tvDuaEntryReference.text = dua.reference

      // Benefit note if present
      val benefitText = dua.getBenefit(context)
      if (benefitText.isNotBlank()) {
        binding.tvDuaEntryBenefit.visibility = View.VISIBLE
        binding.tvDuaEntryBenefit.text = context.getString(R.string.benefit_format, benefitText)
      } else {
        binding.tvDuaEntryBenefit.visibility = View.GONE
      }

      // Favorite state
      val isFav = MyPreferences.isDuaFavorite(context, dua.id)
      binding.btnDuaFavorite.setImageResource(
        if (isFav) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
      )

      binding.btnDuaFavorite.setOnClickListener {
        val nowFav = MyPreferences.toggleDuaFavorite(context, dua.id)
        binding.btnDuaFavorite.setImageResource(
          if (nowFav) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
        )
        Toast.makeText(
          context,
          context.getString(if (nowFav) R.string.added_to_favorites else R.string.removed_from_favorites),
          Toast.LENGTH_SHORT
        ).show()
      }

      // Share button action
      binding.btnDuaShare.setOnClickListener {
        val localizedTitle = dua.getTitle(context)
        val localizedTrans = dua.getTranslation(context)
        val localizedBenefit = dua.getBenefit(context)
        val shareBody = buildString {
          append(localizedTitle)
          append("\n\n")
          append(dua.arabic)
          append("\n\n\"")
          append(localizedTrans)
          append("\"\n\n")
          append(context.getString(R.string.reference_prefix))
          append(dua.reference)
          if (localizedBenefit.isNotBlank()) {
            append("\n")
            append(context.getString(R.string.benefit_format, localizedBenefit))
          }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_SUBJECT, localizedTitle)
          putExtra(Intent.EXTRA_TEXT, shareBody)
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_supplication)))
      }

      // Note: As requested, tapping the card does not navigate away to detail screen.
      // Optional listener preserved for callers if needed:
      onSelectDua?.let { listener ->
        itemView.setOnClickListener { listener(dua) }
      }
    }
  }
}
