package fr.jnda.android.flashalert.ui

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.databinding.FragmentTemplateConfigBinding
import fr.jnda.android.flashalert.impl.CameraAccess
import fr.jnda.android.flashalert.tools.ScreenFlashController
import fr.jnda.android.flashalert.tools.TemplateProvider

class TemplateConfigFragment : Fragment() {

    private var _binding: FragmentTemplateConfigBinding? = null
    private val binding get() = _binding!!
    private lateinit var cameraAccess: CameraAccess
    private lateinit var templateType: String
    private var isTesting = false
    private var testTimeoutJob: Job? = null
    private var visualAnimationJob: Job? = null
    private var maxBrightnessLevels = 1
    private val presetChips = mutableListOf<Pair<TemplateProvider.PatternPreset, Chip>>()

    companion object {
        const val ARG_TYPE = "template_type"

        fun newInstance(type: String): TemplateConfigFragment {
            val fragment = TemplateConfigFragment()
            val args = Bundle()
            args.putString(ARG_TYPE, type)
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        templateType = arguments?.getString(ARG_TYPE) ?: "default"
        cameraAccess = CameraAccess(requireContext())
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTemplateConfigBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupToolbar()
        setupPresets()
        loadData()
        setupListeners()
    }

    private fun setupPresets() {
        val group = binding.chipGroupPresets
        group.removeAllViews()
        presetChips.clear()
        val density = resources.displayMetrics.density
        for (preset in TemplateProvider.PRESETS) {
            val chip = Chip(requireContext()).apply {
                text = getString(preset.labelRes)
                isCheckable = false
                chipCornerRadius = 17f * density
                setEnsureMinTouchTargetSize(false)
                setOnClickListener {
                    binding.editPattern.setText(preset.pattern)
                    binding.editPattern.setSelection(preset.pattern.length)
                    highlightMatchingPreset(preset.pattern)
                    Snackbar.make(
                        binding.root,
                        getString(R.string.preset_applied, getString(preset.labelRes)),
                        Snackbar.LENGTH_SHORT
                    ).show()
                }
            }
            presetChips.add(preset to chip)
            group.addView(chip)
        }
    }

    private fun highlightMatchingPreset(rawPattern: String) {
        val ctx = context ?: return
        val normalized = rawPattern.replace(" ", "")
        val amberSoft = ContextCompat.getColor(ctx, R.color.beacon_amber_soft)
        val amberStroke = ContextCompat.getColor(ctx, R.color.beacon_amber)
        val amberInk = ContextCompat.getColor(ctx, R.color.beacon_amber_ink)
        val surfaceAlt = ContextCompat.getColor(ctx, R.color.beacon_surface_alt)
        val borderSubtle = ContextCompat.getColor(ctx, R.color.beacon_border_subtle)
        val textPrimary = ContextCompat.getColor(ctx, R.color.beacon_text_primary)
        val density = resources.displayMetrics.density

        for ((preset, chip) in presetChips) {
            val matched = preset.pattern.replace(" ", "") == normalized
            chip.chipBackgroundColor = ColorStateList.valueOf(if (matched) amberSoft else surfaceAlt)
            chip.chipStrokeColor = ColorStateList.valueOf(if (matched) amberStroke else borderSubtle)
            chip.chipStrokeWidth = (if (matched) 1.5f else 1f) * density
            chip.setTextColor(if (matched) amberInk else textPrimary)
        }
    }

    private fun setupToolbar() {
        val titleText = when (templateType) {
            "call" -> getString(R.string.event_call)
            "sms" -> getString(R.string.event_sms)
            "apps" -> getString(R.string.event_apps)
            else -> getString(R.string.flash_configuration_title)
        }
        binding.toolbar.title = titleText
        binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_back_black_24dp)
        binding.toolbar.setNavigationOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, windowInsets ->
            val systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.appBarLayout.updatePadding(top = systemBars.top)
            binding.nestedScrollView.updatePadding(bottom = systemBars.bottom)
            windowInsets
        }
    }

    private fun loadData() {
        val currentPatternArray = TemplateProvider.getPattern(requireContext(), templateType)
        val formatted = currentPatternArray.joinToString(", ")
        binding.editPattern.setText(formatted)
        highlightMatchingPreset(formatted)

        maxBrightnessLevels = TemplateProvider.getMaxBrightness(requireContext()).coerceAtLeast(1)
        if (maxBrightnessLevels > 1) {
            binding.cardBrightness.isVisible = true
            binding.sliderBrightness.valueTo = maxBrightnessLevels.toFloat()

            val currentBrightness = TemplateProvider.getBrightness(requireContext(), templateType)
            val safeBrightness = currentBrightness.coerceIn(1, maxBrightnessLevels)
            binding.sliderBrightness.value = safeBrightness.toFloat()
            binding.textBrightnessValue.text = getString(R.string.torch_brightness_level, safeBrightness, maxBrightnessLevels)
        } else {
            binding.cardBrightness.isVisible = false
        }

        val currentFlashCount = TemplateProvider.getFlashCount(requireContext(), templateType)
        binding.sliderFlashCount.value = currentFlashCount.toFloat()
        updateFlashCountSummary(currentFlashCount)
    }

    private fun updateFlashCountSummary(count: Int) {
        binding.textFlashCountSummary.text = if (count == 0) {
            getString(R.string.flash_count_infinite)
        } else {
            getString(R.string.flash_count_suffix, count)
        }
    }

    private fun setupListeners() {
        binding.btnTestFlash.setOnClickListener {
            if (isTesting) {
                stopTest()
            } else {
                startTest()
            }
        }

        binding.btnSave.setOnClickListener {
            saveConfiguration()
        }

        binding.sliderBrightness.addOnChangeListener { _, value, _ ->
            binding.textBrightnessValue.text = getString(
                R.string.torch_brightness_level,
                value.toInt().coerceIn(1, maxBrightnessLevels),
                maxBrightnessLevels
            )
        }

        binding.sliderFlashCount.addOnChangeListener { _, value, _ ->
            updateFlashCountSummary(value.toInt())
        }
    }

    private fun startTest() {
        val patternString = binding.editPattern.text?.toString().orEmpty()
        if (patternString.isBlank()) {
            Toast.makeText(requireContext(), R.string.empty_pattern, Toast.LENGTH_SHORT).show()
            return
        }
        val parsedPattern = TemplateProvider.parsePositivePattern(patternString)
        if (parsedPattern == null) {
            Toast.makeText(requireContext(), R.string.invalid_pattern_positive, Toast.LENGTH_LONG).show()
            return
        }

        val brightness = if (binding.cardBrightness.isVisible) {
            binding.sliderBrightness.value.toInt()
        } else {
            1
        }

        if (ScreenFlashController.shouldFlashScreen(requireContext()) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            !Settings.canDrawOverlays(requireContext())
        ) {
            Snackbar.make(binding.root, R.string.screen_flash_overlay_required, Snackbar.LENGTH_LONG).show()
        }

        isTesting = true
        binding.btnTestFlash.text = getString(R.string.stop_test)
        val flashCount = binding.sliderFlashCount.value.toInt()
        cameraAccess.toggleStroboscope(parsedPattern, brightness, flashCount, eventType = "test")
        startVisualAnimation(parsedPattern, flashCount)

        val totalPatternDuration = parsedPattern.sum()
        val testDuration = if (flashCount == 0) {
            15000L
        } else {
            ((totalPatternDuration * flashCount) + 500L).coerceIn(5000L, 25000L)
        }

        testTimeoutJob?.cancel()
        testTimeoutJob = viewLifecycleOwner.lifecycleScope.launch {
            delay(testDuration)
            if (isTesting && _binding != null) {
                stopTest()
            }
        }
    }

    private fun startVisualAnimation(pattern: Array<Long>, flashCount: Int) {
        stopVisualAnimation()
        visualAnimationJob = viewLifecycleOwner.lifecycleScope.launch {
            var cycles = 0
            while (isTesting) {
                if (flashCount > 0 && cycles >= flashCount) break
                for (i in pattern.indices) {
                    if (!isTesting) break
                    val duration = pattern[i]
                    if (duration <= 0) continue

                    val isOn = i % 2 == 0
                    if (isOn) {
                        animateIndicatorOn(duration)
                    } else {
                        animateIndicatorOff(duration)
                    }
                    delay(duration)
                }
                cycles++
            }
            animateIndicatorOff(200)
        }
    }

    private fun animateIndicatorOn(duration: Long) {
        if (_binding == null) return
        val animDuration = duration.coerceAtMost(100L)
        val alphaAnim = ObjectAnimator.ofFloat(binding.flashTestIndicator, "alpha", binding.flashTestIndicator.alpha, 1.0f).setDuration(animDuration)
        val scaleXAnim = ObjectAnimator.ofFloat(binding.flashTestIndicator, "scaleX", binding.flashTestIndicator.scaleX, 1.28f).setDuration(animDuration)
        val scaleYAnim = ObjectAnimator.ofFloat(binding.flashTestIndicator, "scaleY", binding.flashTestIndicator.scaleY, 1.28f).setDuration(animDuration)

        val animatorSet = AnimatorSet()
        animatorSet.playTogether(alphaAnim, scaleXAnim, scaleYAnim)
        animatorSet.start()
    }

    private fun animateIndicatorOff(duration: Long) {
        if (_binding == null) return
        val animDuration = duration.coerceAtMost(100L)
        val alphaAnim = ObjectAnimator.ofFloat(binding.flashTestIndicator, "alpha", binding.flashTestIndicator.alpha, 0.20f).setDuration(animDuration)
        val scaleXAnim = ObjectAnimator.ofFloat(binding.flashTestIndicator, "scaleX", binding.flashTestIndicator.scaleX, 1.0f).setDuration(animDuration)
        val scaleYAnim = ObjectAnimator.ofFloat(binding.flashTestIndicator, "scaleY", binding.flashTestIndicator.scaleY, 1.0f).setDuration(animDuration)

        val animatorSet = AnimatorSet()
        animatorSet.playTogether(alphaAnim, scaleXAnim, scaleYAnim)
        animatorSet.start()
    }

    private fun stopVisualAnimation() {
        visualAnimationJob?.cancel()
        visualAnimationJob = null
        if (_binding != null) {
            animateIndicatorOff(200)
        }
    }

    private fun stopTest() {
        isTesting = false
        _binding?.btnTestFlash?.text = getString(R.string.btn_test_flash)
        cameraAccess.stopStroboscope()
        stopVisualAnimation()
        testTimeoutJob?.cancel()
        testTimeoutJob = null
    }

    private fun saveConfiguration() {
        val patternString = binding.editPattern.text?.toString().orEmpty()
        if (patternString.isBlank()) {
            Toast.makeText(requireContext(), R.string.empty_pattern, Toast.LENGTH_SHORT).show()
            return
        }
        val parsedPattern = TemplateProvider.parsePositivePattern(patternString)
        if (parsedPattern == null) {
            Toast.makeText(requireContext(), R.string.invalid_pattern_positive, Toast.LENGTH_LONG).show()
            return
        }

        TemplateProvider.setPattern(requireContext(), templateType, parsedPattern.joinToString(","))
        if (binding.cardBrightness.isVisible) {
            val brightness = binding.sliderBrightness.value.toInt()
            TemplateProvider.setBrightness(requireContext(), templateType, brightness)
        }

        val flashCount = binding.sliderFlashCount.value.toInt()
        TemplateProvider.setFlashCount(requireContext(), templateType, flashCount)

        val rootView: View = requireActivity().findViewById(android.R.id.content)
        Snackbar.make(rootView, R.string.snackbar_template_saved, Snackbar.LENGTH_SHORT).show()
        requireActivity().onBackPressedDispatcher.onBackPressed()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (isTesting) {
            stopTest()
        }
        _binding = null
    }
}
