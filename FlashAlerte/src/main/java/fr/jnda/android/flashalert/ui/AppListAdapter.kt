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

class AppListAdapter(
    private val pm: PackageManager,
    private val onAppSelected: (AppItem, Boolean) -> Unit,
    private val onProfileClick: (AppItem) -> Unit
) : ListAdapter<AppItem, AppListAdapter.AppViewHolder>(AppDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val binding = ItemAppSelectionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return AppViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class AppViewHolder(private val binding: ItemAppSelectionBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: AppItem) {
            binding.appName.text = item.name
            binding.packageName.text = item.packageId
            
            binding.appIcon.setImageDrawable(
                try {
                    pm.getApplicationIcon(item.packageId)
                } catch (e: PackageManager.NameNotFoundException) {
                    ContextCompat.getDrawable(binding.root.context, R.mipmap.ic_default_icon)
                }
            )

            binding.appSwitch.setOnCheckedChangeListener(null)
            binding.appSwitch.isChecked = item.selected
            
            if (item.selected) {
                binding.appProfile.visibility = android.view.View.VISIBLE
                val profileName = item.profileId ?: "apps"
                val displayName = if (profileName == "apps") binding.root.context.getString(R.string.default_apps_profile) else profileName
                binding.appProfile.text = binding.root.context.getString(R.string.label_profile, displayName)
            } else {
                binding.appProfile.visibility = android.view.View.GONE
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
