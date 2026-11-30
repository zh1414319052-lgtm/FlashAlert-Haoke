package fr.jnda.android.flashalert.ui.onboarding

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.databinding.FragmentOnboardingQuickConfigBinding

class QuickConfigStepFragment : Fragment() {

    private var _binding: FragmentOnboardingQuickConfigBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOnboardingQuickConfigBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())

        binding.switchOnboardingCalls.isChecked = prefs.getBoolean("event_call", false)
        binding.switchOnboardingSms.isChecked = prefs.getBoolean("event_sms", false)

        binding.switchOnboardingCalls.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("event_call", isChecked).apply()
        }

        binding.switchOnboardingSms.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("event_sms", isChecked).apply()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
