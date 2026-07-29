package fr.jnda.android.flashalert.ui.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.databinding.FragmentOnboardingPermissionsBinding
import fr.jnda.android.flashalert.tools.PermissionHelper

class PermissionsStepFragment : Fragment() {

    private var _binding: FragmentOnboardingPermissionsBinding? = null
    private val binding get() = _binding!!
    private lateinit var permissionHelper: PermissionHelper

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOnboardingPermissionsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        permissionHelper = PermissionHelper(requireActivity())

        binding.btnGrantPermissions.setOnClickListener {
            val permissions = mutableListOf(
                Manifest.permission.RECEIVE_SMS,
                Manifest.permission.RECEIVE_MMS,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.READ_CALL_LOG
            )
            if (android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.Q) {
                permissions.add(Manifest.permission.CAMERA)
            }
            permissionHelper.askPermission(*permissions.toTypedArray())
            if (!permissionHelper.canReadNotifications()) {
                permissionHelper.buildNotificationServiceAlertDialog().show()
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        updatePermissionStatuses()
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatuses()
    }

    private fun updatePermissionStatuses() {
        val colorGranted = com.google.android.material.color.MaterialColors.getColor(binding.root, androidx.appcompat.R.attr.colorPrimary, android.graphics.Color.GREEN)
        val colorDenied = com.google.android.material.color.MaterialColors.getColor(binding.root, androidx.appcompat.R.attr.colorError, android.graphics.Color.RED)

        // Camera (Legacy SDK <= 29)
        if (android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.Q) {
            binding.itemCameraPermission.visibility = View.VISIBLE
            val cameraGranted = permissionHelper.cameraHasPermission()
            binding.txtCameraStatus.text = getString(if (cameraGranted) R.string.permission_status_authorized else R.string.permission_status_denied)
            binding.txtCameraStatus.setTextColor(if (cameraGranted) colorGranted else colorDenied)
        } else {
            binding.itemCameraPermission.visibility = View.GONE
        }

        // Calls
        val callsGranted = permissionHelper.callHasPermission()
        binding.txtCallsStatus.text = getString(if (callsGranted) R.string.permission_status_authorized else R.string.permission_status_denied)
        binding.txtCallsStatus.setTextColor(if (callsGranted) colorGranted else colorDenied)

        // SMS
        val smsGranted = permissionHelper.smsHasPermission()
        binding.txtSmsStatus.text = getString(if (smsGranted) R.string.permission_status_authorized else R.string.permission_status_denied)
        binding.txtSmsStatus.setTextColor(if (smsGranted) colorGranted else colorDenied)

        // Notification Listener
        val notifGranted = permissionHelper.canReadNotifications()
        binding.txtNotificationStatus.text = getString(if (notifGranted) R.string.permission_status_authorized else R.string.permission_status_denied)
        binding.txtNotificationStatus.setTextColor(if (notifGranted) colorGranted else colorDenied)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
