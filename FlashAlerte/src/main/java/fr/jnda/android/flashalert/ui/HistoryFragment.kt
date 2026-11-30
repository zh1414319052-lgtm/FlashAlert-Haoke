package fr.jnda.android.flashalert.ui

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.ImageViewCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.snackbar.Snackbar
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.databinding.FragmentHistoryBinding
import fr.jnda.android.flashalert.databinding.ItemHistoryBinding
import fr.jnda.android.flashalert.tools.AlertHistoryStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryFragment : Fragment() {

    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!
    private val adapter = HistoryAdapter()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.historyToolbar.setNavigationIcon(R.drawable.ic_arrow_back_black_24dp)
        binding.historyToolbar.setNavigationOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        val initialBottom = binding.recyclerHistory.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.appBarLayout.updatePadding(top = insets.top)
            binding.recyclerHistory.updatePadding(bottom = initialBottom + insets.bottom)
            windowInsets
        }

        binding.recyclerHistory.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerHistory.adapter = adapter

        binding.btnClearHistory.setOnClickListener {
            AlertHistoryStore.clear(requireContext())
            loadHistory()
            Snackbar.make(binding.root, R.string.history_cleared, Snackbar.LENGTH_SHORT).show()
        }

        loadHistory()
    }

    override fun onResume() {
        super.onResume()
        loadHistory()
    }

    private fun loadHistory() {
        val entries = AlertHistoryStore.getEntries(requireContext())
        adapter.submit(entries)
        val hasItems = entries.isNotEmpty()
        binding.recyclerHistory.isVisible = hasItems
        binding.emptyHistoryState.isVisible = !hasItems
        binding.btnClearHistory.isEnabled = hasItems
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class HistoryAdapter : RecyclerView.Adapter<HistoryAdapter.VH>() {

        private var items: List<AlertHistoryStore.Entry> = emptyList()
        private val dateFormat = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault())

        fun submit(newItems: List<AlertHistoryStore.Entry>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val binding = ItemHistoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(binding, dateFormat)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            holder.bind(items[position])
        }

        override fun getItemCount(): Int = items.size

        class VH(
            private val binding: ItemHistoryBinding,
            private val dateFormat: SimpleDateFormat
        ) : RecyclerView.ViewHolder(binding.root) {

            fun bind(entry: AlertHistoryStore.Entry) {
                val ctx = binding.root.context

                val iconRes = when (entry.eventType) {
                    AlertHistoryStore.EVENT_CALL -> R.drawable.ic_call
                    AlertHistoryStore.EVENT_SMS -> R.drawable.ic_sms
                    AlertHistoryStore.EVENT_TORCH, AlertHistoryStore.EVENT_SOS -> R.drawable.ic_torch_24dp
                    AlertHistoryStore.EVENT_STOP -> R.drawable.ic_pause_24dp
                    else -> R.drawable.ic_notifications
                }
                binding.imgHistoryIcon.setImageResource(iconRes)

                val displaySource = when (entry.source) {
                    AlertHistoryStore.EVENT_TORCH -> ctx.getString(R.string.history_source_torch)
                    AlertHistoryStore.EVENT_SOS -> ctx.getString(R.string.history_source_sos)
                    AlertHistoryStore.REASON_STOPPED_FLIP -> ctx.getString(R.string.history_source_quick_stop)
                    AlertHistoryStore.REASON_STOPPED_VOLUME -> ctx.getString(R.string.history_source_quick_stop)
                    "Call" -> ctx.getString(R.string.event_call)
                    "SMS" -> ctx.getString(R.string.event_sms)
                    else -> entry.source
                }
                binding.textHistorySource.text = displaySource

                val reasonRes = when (entry.reasonCode) {
                    AlertHistoryStore.REASON_TRIGGERED -> R.string.history_reason_triggered
                    AlertHistoryStore.REASON_TRIGGERED_VIP -> R.string.history_reason_triggered_vip
                    AlertHistoryStore.REASON_INACTIVE -> R.string.history_reason_inactive
                    AlertHistoryStore.REASON_PAUSED -> R.string.history_reason_paused
                    AlertHistoryStore.REASON_DEBOUNCE -> R.string.history_reason_debounce
                    AlertHistoryStore.REASON_SCREEN_ON -> R.string.history_reason_screen_on
                    AlertHistoryStore.REASON_DND -> R.string.history_reason_dnd
                    AlertHistoryStore.REASON_QUIET_HOURS -> R.string.history_reason_quiet_hours
                    AlertHistoryStore.REASON_NOT_FLAT -> R.string.history_reason_not_flat
                    AlertHistoryStore.REASON_BATTERY_LOW -> R.string.history_reason_battery_low
                    AlertHistoryStore.REASON_RINGER_NORMAL -> R.string.history_reason_ringer_normal
                    AlertHistoryStore.REASON_POCKET -> R.string.history_reason_pocket
                    AlertHistoryStore.REASON_KEYWORD_BLACKLIST -> R.string.history_reason_keyword_blacklist
                    AlertHistoryStore.REASON_KEYWORD_WHITELIST -> R.string.history_reason_keyword_whitelist
                    AlertHistoryStore.REASON_STOPPED_FLIP -> R.string.history_reason_stopped_flip
                    AlertHistoryStore.REASON_STOPPED_VOLUME -> R.string.history_reason_stopped_volume
                    AlertHistoryStore.REASON_TORCH_ON -> R.string.history_reason_torch_on
                    AlertHistoryStore.REASON_SOS_ON -> R.string.history_reason_sos_on
                    else -> R.string.history_reason_triggered
                }
                binding.textHistoryReason.text = ctx.getString(reasonRes)
                binding.textHistoryTime.text = dateFormat.format(Date(entry.timestampMs))

                val badgeTextRes: Int
                val accentColorRes: Int
                val pillBgRes: Int
                val iconBgRes: Int

                when {
                    entry.reasonCode == AlertHistoryStore.REASON_TRIGGERED_VIP -> {
                        badgeTextRes = R.string.history_badge_vip
                        accentColorRes = R.color.beacon_amber_ink
                        pillBgRes = R.drawable.bg_pill_amber
                        iconBgRes = R.drawable.bg_icon_badge_amber
                    }
                    entry.eventType == AlertHistoryStore.EVENT_STOP -> {
                        badgeTextRes = R.string.history_badge_stopped
                        accentColorRes = R.color.beacon_text_secondary
                        pillBgRes = R.drawable.bg_pill_neutral
                        iconBgRes = R.drawable.bg_icon_badge_neutral
                    }
                    entry.triggered -> {
                        badgeTextRes = R.string.history_badge_triggered
                        accentColorRes = R.color.beacon_teal
                        pillBgRes = R.drawable.bg_pill_teal
                        iconBgRes = R.drawable.bg_icon_badge_teal
                    }
                    else -> {
                        badgeTextRes = R.string.history_badge_blocked
                        accentColorRes = R.color.beacon_danger
                        pillBgRes = R.drawable.bg_pill_danger
                        iconBgRes = R.drawable.bg_icon_badge_neutral
                    }
                }

                val accentColor = ContextCompat.getColor(ctx, accentColorRes)
                binding.viewHistoryAccentBar.setBackgroundColor(accentColor)
                binding.badgeHistoryIcon.setBackgroundResource(iconBgRes)
                ImageViewCompat.setImageTintList(binding.imgHistoryIcon, ColorStateList.valueOf(accentColor))
                binding.textHistoryBadge.text = ctx.getString(badgeTextRes)
                binding.textHistoryBadge.setBackgroundResource(pillBgRes)
                binding.textHistoryBadge.setTextColor(accentColor)
            }
        }
    }
}
