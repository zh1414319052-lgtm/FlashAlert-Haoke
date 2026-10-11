package fr.jnda.android.flashalert.ui

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.databinding.FragmentTemplateConfigBinding
import fr.jnda.android.flashalert.impl.CameraAccess
import fr.jnda.android.flashalert.tools.TemplateProvider
import java.util.Timer
import java.util.TimerTask

class TemplateConfigFragment : Fragment() {

    private var _binding: FragmentTemplateConfigBinding? = null
    private val binding get() = _binding!!
    private lateinit var cameraAccess: CameraAccess
    private lateinit var templateType: String
    private var isTesting = false
    private var testTimer: Timer? = null
    private var visualAnimationJob: Job? = null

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
        loadData()
        setupListeners()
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
        binding.editPattern.setText(currentPatternArray.joinToString(", "))

        val maxBrightness = TemplateProvider.getMaxBrightness(requireContext())
        if (maxBrightness > 1) {
            binding.cardBrightness.isVisible = true
            binding.sliderBrightness.valueTo = maxBrightness.toFloat()
            
            val currentBrightness = TemplateProvider.getBrightness(requireContext(), templateType)
            val safeBrightness = if (currentBrightness > maxBrightness) maxBrightness else currentBrightness
            binding.sliderBrightness.value = safeBrightness.toFloat()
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

        binding.sliderFlashCount.addOnChangeListener { _, value, _ ->
            updateFlashCountSummary(value.toInt())
        }
    }

    private fun startTest() {
        val patternString = binding.editPattern.text.toString()
        val parsedPattern = try {
            patternString.split(",").map { it.trim().toLong() }.toTypedArray()
        } catch (e: Exception) {
            Toast.makeText(requireContext(), R.string.invalid_pattern, Toast.LENGTH_SHORT).show()
            return
        }

        if (parsedPattern.isEmpty()) {
             Toast.makeText(requireContext(), R.string.empty_pattern, Toast.LENGTH_SHORT).show()
             return
        }

        val brightness = if (binding.cardBrightness.isVisible) {
            binding.sliderBrightness.value.toInt()
        } else {
            1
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

        testTimer = Timer()
        testTimer?.schedule(object : TimerTask() {
            override fun run() {
                requireActivity().runOnUiThread {
                    stopTest()
                }
            }
        }, testDuration)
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
        val scaleXAnim = ObjectAnimator.ofFloat(binding.flashTestIndicator, "scaleX", binding.flashTestIndicator.scaleX, 1.25f).setDuration(animDuration)
        val scaleYAnim = ObjectAnimator.ofFloat(binding.flashTestIndicator, "scaleY", binding.flashTestIndicator.scaleY, 1.25f).setDuration(animDuration)

        val animatorSet = AnimatorSet()
        animatorSet.playTogether(alphaAnim, scaleXAnim, scaleYAnim)
        animatorSet.start()
    }

    private fun animateIndicatorOff(duration: Long) {
        if (_binding == null) return
        val animDuration = duration.coerceAtMost(100L)
        val alphaAnim = ObjectAnimator.ofFloat(binding.flashTestIndicator, "alpha", binding.flashTestIndicator.alpha, 0.15f).setDuration(animDuration)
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
        binding.btnTestFlash.text = getString(R.string.btn_test_flash)
        cameraAccess.stopStroboscope()
        stopVisualAnimation()
        testTimer?.cancel()
        testTimer = null
    }

    private fun saveConfiguration() {
        val patternString = binding.editPattern.text.toString()
        try {
            patternString.split(",").map { it.trim().toLong() }
        } catch (e: Exception) {
            Toast.makeText(requireContext(), R.string.invalid_pattern_format, Toast.LENGTH_LONG).show()
            return
        }

        TemplateProvider.setPattern(requireContext(), templateType, patternString)
        if (binding.cardBrightness.isVisible) {
            val brightness = binding.sliderBrightness.value.toInt()
            TemplateProvider.setBrightness(requireContext(), templateType, brightness)
        }

        val flashCount = binding.sliderFlashCount.value.toInt()
        TemplateProvider.setFlashCount(requireContext(), templateType, flashCount)

        val rootView: View = requireActivity().findViewById(android.R.id.content)
        com.google.android.material.snackbar.Snackbar.make(rootView, R.string.snackbar_template_saved, com.google.android.material.snackbar.Snackbar.LENGTH_SHORT).show()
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
