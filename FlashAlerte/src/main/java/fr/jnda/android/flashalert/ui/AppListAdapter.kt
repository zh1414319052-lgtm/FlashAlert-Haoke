package fr.jnda.android.flashalert.ui

import android.content.pm.PackageManager
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.databinding.ItemAppSelectionBinding
import fr.jnda.android.flashalert.poko.AppItem
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.MaterialColors
import android.text.SpannableString
import android.text.Spannable
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.graphics.Color

class AppListAdapter(
    private val pm: PackageManager,
    private val onAppSelected: (AppItem, Boolean) -> Unit,
    private val onProfileClick: (AppItem) -> Unit
) : ListAdapter<AppItem, AppListAdapter.AppViewHolder>(AppDiffCallback()) {

    private var activePackages: Set<String> = emptySet()

    fun setActivePackages(packages: Set<String>) {
        this.activePackages = packages
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val binding = ItemAppSelectionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return AppViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class AppViewHolder(private val binding: ItemAppSelectionBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: AppItem) {
            val context = binding.root.context
            val hasActiveNotification = activePackages.contains(item.packageId)

            val getAttrColor = { attrName: String, defaultColor: Int ->
                val attrId = context.resources.getIdentifier(attrName, "attr", context.packageName)
                if (attrId != 0) {
                    MaterialColors.getColor(context, attrId, defaultColor)
                } else {
                    defaultColor
                }
            }

            if (hasActiveNotification) {
                val primaryColor = getAttrColor("colorPrimary", Color.BLUE)
                val text = "●  ${item.name}"
                val spannable = SpannableString(text)
                spannable.setSpan(
                    ForegroundColorSpan(primaryColor),
                    0, 1,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                binding.appName.text = spannable
            } else {
                binding.appName.text = item.name
            }

            binding.packageName.text = item.packageId
            
            binding.appIcon.setImageDrawable(
                try {
                    pm.getApplicationIcon(item.packageId)
                } catch (e: PackageManager.NameNotFoundException) {
                    ContextCompat.getDrawable(binding.root.context, R.mipmap.ic_default_icon)
                }
            )

            val cardView = binding.root as MaterialCardView
            val dpToPx = { dp: Int ->
                TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP,
                    dp.toFloat(),
                    context.resources.displayMetrics
                ).toInt()
            }

            val amberColor = ContextCompat.getColor(context, R.color.beacon_amber)
            val outlineColor = ContextCompat.getColor(context, R.color.beacon_border_subtle)
            when {
                hasActiveNotification -> {
                    cardView.strokeColor = amberColor
                    cardView.strokeWidth = dpToPx(2)
                }
                item.selected -> {
                    cardView.strokeColor = amberColor
                    cardView.strokeWidth = dpToPx(1)
                }
                else -> {
                    cardView.strokeColor = outlineColor
                    cardView.strokeWidth = dpToPx(1)
                }
            }

            binding.appSwitch.setOnCheckedChangeListener(null)
            binding.appSwitch.isChecked = item.selected
            
            if (item.selected) {
                binding.rowAppMeta.visibility = android.view.View.VISIBLE
                val profileName = item.profileId ?: "apps"
                val displayName = if (profileName == "apps") context.getString(R.string.default_apps_profile) else profileName
                val customColorHex = fr.jnda.android.flashalert.tools.ScreenFlashController.getAppCustomColorHex(context, item.packageId)
                if (customColorHex != null) {
                    val colorInt = try {
                        Color.parseColor(customColorHex)
                    } catch (_: Exception) {
                        Color.YELLOW
                    }
                    binding.viewAppColorDot.visibility = android.view.View.VISIBLE
                    binding.viewAppColorDot.background = android.graphics.drawable.GradientDrawable().apply {
                        shape = android.graphics.drawable.GradientDrawable.OVAL
                        setColor(colorInt)
                        setStroke(dpToPx(1), Color.GRAY)
                    }
                } else {
                    binding.viewAppColorDot.visibility = android.view.View.GONE
                }
                binding.appProfile.text = context.getString(R.string.label_profile, displayName)
            } else {
                binding.rowAppMeta.visibility = android.view.View.GONE
            }
            
            binding.appSwitch.setOnCheckedChangeListener { _, isChecked ->
                item.selected = isChecked
                onAppSelected(item, isChecked)
            }

            binding.root.setOnClickListener {
                if (item.selected) {
                    onProfileClick(item)
                } else {
                    binding.appSwitch.toggle()
                }
            }
        }
    }

    class AppDiffCallback : DiffUtil.ItemCallback<AppItem>() {
        override fun areItemsTheSame(oldItem: AppItem, newItem: AppItem): Boolean {
            return oldItem.packageId == newItem.packageId
        }

        override fun areContentsTheSame(oldItem: AppItem, newItem: AppItem): Boolean {
            return oldItem == newItem
        }
    }
}
