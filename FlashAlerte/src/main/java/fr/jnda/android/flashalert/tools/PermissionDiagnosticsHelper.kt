package fr.jnda.android.flashalert.tools

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.core.content.ContextCompat
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.FragmentActivity
import com.google.android.material.button.MaterialButton
import fr.jnda.android.flashalert.R

class PermissionDiagnosticsHelper(
    private val activity: FragmentActivity,
    private val permissionHelper: PermissionHelper,
    private val onRequestPermission: (action: () -> Unit) -> Unit
) {

    private var diagnosticDialog: AlertDialog? = null
    private var diagnosticContainer: LinearLayout? = null

    val isShowing: Boolean
        get() = diagnosticDialog?.isShowing == true

    fun showDialog() {
        val context = activity
        val builder = MaterialAlertDialogBuilder(context)
        builder.setTitle(R.string.permission_diagnostic_title)

        val scrollView = NestedScrollView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        scrollView.addView(container)
        builder.setView(scrollView)

        builder.setPositiveButton(R.string.ok) { dialog, _ -> dialog.dismiss() }
        val dialog = builder.create()
        diagnosticDialog = dialog
        diagnosticContainer = container
        refreshDiagnostics()
        dialog.show()
    }

    fun dismissDialog() {
        diagnosticDialog?.dismiss()
    }

    fun refreshDiagnostics() {
        val container = diagnosticContainer ?: return
        val context = activity
        container.removeAllViews()

        // 1. Camera (Only required for SDK < 30)
        val cameraGranted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R || permissionHelper.cameraHasPermission()
        addDiagnosticRow(
            container,
            R.drawable.ic_flash_enabled,
            R.string.permission_camera_title,
            R.string.permission_camera_desc,
            cameraGranted
        ) {
            onRequestPermission {
                permissionHelper.askPermission(Manifest.permission.CAMERA)
            }
        }

        // 2. Notification Access
        val notifGranted = permissionHelper.canReadNotifications()
        addDiagnosticRow(
            container,
            R.drawable.ic_notifications,
            R.string.permission_notification_title,
            R.string.permission_notification_desc,
            notifGranted
        ) {
            onRequestPermission {
                permissionHelper.buildNotificationServiceAlertDialog().show()
            }
        }

        // 3. SMS
        val smsGranted = permissionHelper.smsHasPermission()
        addDiagnosticRow(
            container,
            R.drawable.ic_sms,
            R.string.permission_sms_title,
            R.string.permission_sms_desc,
            smsGranted
        ) {
            onRequestPermission {
                permissionHelper.askPermission(Manifest.permission.RECEIVE_SMS, Manifest.permission.RECEIVE_MMS)
            }
        }

        // 4. Calls
        val callGranted = permissionHelper.callHasPermission()
        addDiagnosticRow(
            container,
            R.drawable.ic_call,
            R.string.permission_calls_title,
            R.string.permission_calls_desc,
            callGranted
        ) {
            onRequestPermission {
                permissionHelper.askPermission(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG)
            }
        }

        // 5. Contacts
        val contactsGranted = permissionHelper.contactsHasPermission()
        addDiagnosticRow(
            container,
            R.drawable.ic_contacts_24dp,
            R.string.permission_contacts_title,
            R.string.permission_contacts_desc,
            contactsGranted
        ) {
            onRequestPermission {
                permissionHelper.askPermission(Manifest.permission.READ_CONTACTS)
            }
        }

        // 6. Exact Alarms
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val alarmsGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        addDiagnosticRow(
            container,
            R.drawable.ic_android_24dp,
            R.string.permission_alarms_title,
            R.string.permission_alarms_desc,
            alarmsGranted
        ) {
            onRequestPermission {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    try {
                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        try {
                            context.startActivity(Intent(Settings.ACTION_SETTINGS))
                        } catch (ex: Exception) {
                            // Ignore
                        }
                    }
                }
            }
        }

        // 7. Overlay / Screen Flash (if supported/requested)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val overlayGranted = Settings.canDrawOverlays(context)
            addDiagnosticRow(
                container,
                R.drawable.ic_screen_flash,
                R.string.permission_overlay_title,
                R.string.permission_overlay_desc,
                overlayGranted
            ) {
                onRequestPermission {
                    try {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        try {
                            context.startActivity(Intent(Settings.ACTION_SETTINGS))
                        } catch (ex: Exception) {
                            // Ignore
                        }
                    }
                }
            }
        }

        // 8. Display Notifications (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val postNotifGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

            addDiagnosticRow(
                container,
                R.drawable.ic_notifications,
                R.string.permission_post_notification_title,
                R.string.permission_post_notification_desc,
                postNotifGranted
            ) {
                onRequestPermission {
                    permissionHelper.askPermission(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }

        // 9. Battery Optimization Whitelist (Android 6+, prevents background kills on Chinese OEM ROMs)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
            val batteryIgnored = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
            addDiagnosticRow(
                container,
                R.drawable.ic_android_24dp,
                R.string.permission_battery_opt_title,
                R.string.permission_battery_opt_desc,
                batteryIgnored
            ) {
                onRequestPermission {
                    try {
                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    } catch (_: Exception) {
                        try {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        } catch (_: Exception) {}
                    }
                }
            }
        }
    }

    private fun addDiagnosticRow(
        container: LinearLayout,
        iconRes: Int,
        titleRes: Int,
        descRes: Int,
        isGranted: Boolean,
        onRequest: () -> Unit
    ) {
        val context = activity
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dpToPx(8), 0, dpToPx(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val imageView = ImageView(context).apply {
            setImageResource(iconRes)
            layoutParams = LinearLayout.LayoutParams(dpToPx(24), dpToPx(24)).apply {
                marginEnd = dpToPx(16)
            }
            val primaryColor = com.google.android.material.color.MaterialColors.getColor(
                context,
                androidx.appcompat.R.attr.colorPrimary,
                ContextCompat.getColor(context, R.color.colorPrimary)
            )
            imageTintList = ColorStateList.valueOf(primaryColor)
        }
        row.addView(imageView)

        val textContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dpToPx(16)
            }
        }

        val titleView = TextView(context).apply {
            text = context.getString(titleRes)
            setTextAppearance(android.R.style.TextAppearance_Medium)
            textSize = 15f
        }
        textContainer.addView(titleView)

        val descView = TextView(context).apply {
            text = context.getString(descRes)
            setTextAppearance(android.R.style.TextAppearance_Small)
            val secondaryColor = com.google.android.material.color.MaterialColors.getColor(
                context,
                com.google.android.material.R.attr.colorOnSurfaceVariant,
                ContextCompat.getColor(context, android.R.color.darker_gray)
            )
            setTextColor(secondaryColor)
        }
        textContainer.addView(descView)
        row.addView(textContainer)

        if (isGranted) {
            val authorizedTeal = ContextCompat.getColor(context, R.color.beacon_teal)
            val badge = TextView(context).apply {
                text = context.getString(R.string.permission_status_authorized)
                textSize = 12f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(authorizedTeal)
                setBackgroundResource(R.drawable.bg_pill_teal)
                setPadding(dpToPx(12), dpToPx(5), dpToPx(12), dpToPx(5))
                gravity = Gravity.CENTER
            }
            row.addView(badge)
        } else {
            val ctaBg = ContextCompat.getColor(context, R.color.beacon_cta_bg)
            val ctaFg = ContextCompat.getColor(context, R.color.beacon_cta_fg)
            val button = MaterialButton(context).apply {
                text = context.getString(R.string.btn_grant)
                textSize = 12f
                minHeight = dpToPx(36)
                insetTop = dpToPx(2)
                insetBottom = dpToPx(2)
                cornerRadius = dpToPx(18)
                backgroundTintList = ColorStateList.valueOf(ctaBg)
                setTextColor(ctaFg)
                setPadding(dpToPx(14), dpToPx(4), dpToPx(14), dpToPx(4))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                setOnClickListener {
                    onRequest()
                }
            }
            row.addView(button)
        }

        container.addView(row)

        val separator = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dpToPx(1)
            ).apply {
                topMargin = dpToPx(4)
                bottomMargin = dpToPx(4)
            }
            setBackgroundColor(ContextCompat.getColor(context, android.R.color.darker_gray))
            alpha = 0.2f
        }
        container.addView(separator)
    }

    private fun dpToPx(dp: Int): Int {
        val density = activity.resources.displayMetrics.density
        return (dp * density).toInt()
    }

    fun cleanUp() {
        diagnosticDialog = null
        diagnosticContainer = null
    }
}
