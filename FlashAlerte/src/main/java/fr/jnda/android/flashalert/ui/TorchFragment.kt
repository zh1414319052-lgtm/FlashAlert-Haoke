package fr.jnda.android.flashalert.ui

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.ImageViewCompat
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceManager
import com.google.android.material.snackbar.Snackbar
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.databinding.FragmentTorchBinding
import fr.jnda.android.flashalert.impl.CameraAccess
import fr.jnda.android.flashalert.tools.ScreenFlashController
import fr.jnda.android.flashalert.tools.TemplateProvider

class TorchFragment : Fragment() {

    private var _binding: FragmentTorchBinding? = null
    private val binding get() = _binding!!
    private lateinit var cameraAccess: CameraAccess
    private var maxStrength = 1
    private var currentStrength = 1
    private var pulseAnimator: ObjectAnimator? = null

    companion object {
        private const val KEY_TORCH_BRIGHTNESS = "pref_torch_brightness"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraAccess = CameraAccess(requireContext())
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTorchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.torchToolbar.setNavigationIcon(R.drawable.ic_arrow_back_black_24dp)
        binding.torchToolbar.setNavigationOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.appBarLayout.updatePadding(top = insets.top)
            binding.torchScrollView.updatePadding(bottom = insets.bottom)
            windowInsets
        }

        val prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())
        maxStrength = TemplateProvider.getMaxBrightness(requireContext()).coerceAtLeast(1)
        currentStrength = prefs.getInt(KEY_TORCH_BRIGHTNESS, maxStrength).coerceIn(1, maxStrength)

        if (maxStrength > 1) {
            binding.sliderTorchBrightness.isVisible = true
            binding.textTorchBrightnessUnsupported.isVisible = false
            binding.sliderTorchBrightness.valueFrom = 1f
            binding.sliderTorchBrightness.valueTo = maxStrength.toFloat()
            binding.sliderTorchBrightness.value = currentStrength.toFloat()
            binding.textTorchBrightnessValue.text = getString(R.string.torch_brightness_level, currentStrength, maxStrength)
            binding.sliderTorchBrightness.addOnChangeListener { _, value, _ ->
                currentStrength = value.toInt().coerceIn(1, maxStrength)
                prefs.edit { putInt(KEY_TORCH_BRIGHTNESS, currentStrength) }
                binding.textTorchBrightnessValue.text = getString(R.string.torch_brightness_level, currentStrength, maxStrength)
                if (CameraAccess.isManualTorchOn()) {
                    cameraAccess.setManualTorch(true, currentStrength)
                } else if (CameraAccess.isSosRunning()) {
                    cameraAccess.startSosEmergency(currentStrength)
                }
            }
        } else {
            binding.sliderTorchBrightness.isVisible = false
            binding.textTorchBrightnessUnsupported.isVisible = true
            binding.textTorchBrightnessValue.text = getString(R.string.torch_brightness_standard)
        }

        binding.btnTorchPower.setOnClickListener {
            if (!ScreenFlashController.hasCameraFlashHardware(requireContext())) {
                Snackbar.make(binding.root, R.string.alert_no_flash, Snackbar.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (CameraAccess.isManualTorchOn() || CameraAccess.isSosRunning()) {
                cameraAccess.stopManualTorch()
            } else {
                val ok = cameraAccess.setManualTorch(true, currentStrength)
                if (!ok) {
                    Snackbar.make(binding.root, R.string.torch_toggle_failed, Snackbar.LENGTH_SHORT).show()
                }
            }
            refreshUiState()
        }

        binding.btnToggleSos.setOnClickListener {
            if (!ScreenFlashController.hasCameraFlashHardware(requireContext())) {
                Snackbar.make(binding.root, R.string.alert_no_flash, Snackbar.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (CameraAccess.isSosRunning()) {
                cameraAccess.stopManualTorch()
            } else {
                val ok = cameraAccess.startSosEmergency(currentStrength)
                if (!ok) {
                    Snackbar.make(binding.root, R.string.torch_toggle_failed, Snackbar.LENGTH_SHORT).show()
                }
            }
            refreshUiState()
        }

        refreshUiState()
    }

    override fun onResume() {
        super.onResume()
        refreshUiState()
    }

    private fun isMotionEnabled(): Boolean {
        val ctx = context ?: return false
        return try {
            Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        } catch (_: Exception) {
            true
        }
    }

    private fun stopPulseAnimator() {
        pulseAnimator?.cancel()
        pulseAnimator = null
    }

    private fun refreshUiState() {
        val ctx = context ?: return
        val torchOn = CameraAccess.isManualTorchOn()
        val sosOn = CameraAccess.isSosRunning()
        val active = torchOn || sosOn

        stopPulseAnimator()

        binding.torchCoreButton.setBackgroundResource(
            if (active) R.drawable.bg_torch_core_on else R.drawable.bg_torch_core_off
        )
        ImageViewCompat.setImageTintList(
            binding.imgTorchCenter,
            ColorStateList.valueOf(if (active) Color.parseColor("#111827") else Color.parseColor("#94A3B8"))
        )

        val chamberStroke = when {
            sosOn -> ContextCompat.getColor(ctx, R.color.beacon_danger)
            torchOn -> ContextCompat.getColor(ctx, R.color.beacon_amber)
            else -> ContextCompat.getColor(ctx, R.color.beacon_chamber_stroke)
        }
        binding.cardTorchChamber.strokeColor = chamberStroke

        binding.torchGlowCircle.animate()
            .alpha(if (active) 0.95f else 0.14f)
            .scaleX(if (active) 1.12f else 0.96f)
            .scaleY(if (active) 1.12f else 0.96f)
            .setDuration(200L)
            .start()

        binding.torchOuterHalo.animate()
            .alpha(if (active) 1.0f else 0.12f)
            .scaleX(if (active) 1.08f else 0.94f)
            .scaleY(if (active) 1.08f else 0.94f)
            .setDuration(220L)
            .start()

        if (active && isMotionEnabled()) {
            pulseAnimator = ObjectAnimator.ofPropertyValuesHolder(
                binding.torchOuterHalo,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1.02f, 1.14f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.02f, 1.14f),
                PropertyValuesHolder.ofFloat(View.ALPHA, 0.72f, 1.0f)
            ).apply {
                duration = if (sosOn) 480L else 1200L
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                start()
            }
        }

        binding.textTorchStatus.text = when {
            sosOn -> getString(R.string.torch_status_sos)
            torchOn -> getString(R.string.torch_status_on)
            else -> getString(R.string.torch_status_off)
        }
        binding.textTorchStatus.setTextColor(
            when {
                sosOn -> Color.parseColor("#FCA5A5")
                torchOn -> Color.parseColor("#FBBF24")
                else -> Color.parseColor("#F8FAFC")
            }
        )

        val danger = ContextCompat.getColor(ctx, R.color.beacon_danger)
        val dangerSoft = ContextCompat.getColor(ctx, R.color.beacon_danger_soft)
        val dangerStrong = ContextCompat.getColor(ctx, R.color.beacon_danger_bg_strong)
        val onDangerStrong = ContextCompat.getColor(ctx, R.color.beacon_danger_on_strong)

        binding.btnToggleSos.text = getString(
            if (sosOn) R.string.torch_sos_stop else R.string.torch_sos_start
        )
        if (sosOn) {
            binding.btnToggleSos.backgroundTintList = ColorStateList.valueOf(dangerStrong)
            binding.btnToggleSos.setTextColor(onDangerStrong)
            binding.btnToggleSos.iconTint = ColorStateList.valueOf(onDangerStrong)
            binding.btnToggleSos.strokeColor = ColorStateList.valueOf(dangerStrong)
        } else {
            binding.btnToggleSos.backgroundTintList = ColorStateList.valueOf(dangerSoft)
            binding.btnToggleSos.setTextColor(danger)
            binding.btnToggleSos.iconTint = ColorStateList.valueOf(danger)
            binding.btnToggleSos.strokeColor = ColorStateList.valueOf(danger)
        }
    }

    override fun onDestroyView() {
        stopPulseAnimator()
        super.onDestroyView()
        _binding = null
    }
}
