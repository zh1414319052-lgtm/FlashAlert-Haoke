package fr.jnda.android.flashalert.tools

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import fr.jnda.android.flashalert.R

/**
 * @author x192697
 * @project FlashAlert
 *
 * Création 29/07/18
 *
 *
 */
class PermissionHelper(private val context: Activity){


    fun cameraHasPermission() : Boolean = ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    fun smsHasPermission() : Boolean = (ContextCompat.checkSelfPermission(context,Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context,Manifest.permission.RECEIVE_MMS) == PackageManager.PERMISSION_GRANTED)

    fun callHasPermission() : Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P){
            (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED )

        } else
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
    }

    fun contactsHasPermission() : Boolean = ContextCompat.checkSelfPermission(context,Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun askPermission(vararg permission: String) {
        ActivityCompat.requestPermissions(context, permission, 123)
    }

    fun displayInfo(){
        AlertDialog.Builder(context).apply {
            setTitle(context.getString(R.string.alert_title))
            setMessage(context.getString(R.string.alert_message))
            setPositiveButton(context.getString(R.string.alert_positivebtn)) { _, _ ->  askPermission(Manifest.permission.CAMERA) }
        }.create().show()
    }
}