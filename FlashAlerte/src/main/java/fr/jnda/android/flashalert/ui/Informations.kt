package fr.jnda.android.flashalert.ui

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.Html
import androidx.appcompat.app.AppCompatActivity
import fr.jnda.android.flashalert.R
import kotlinx.android.synthetic.main.activity_informations.*



class Informations : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_informations)
        var pInfo : PackageInfo? = null
        try {
             pInfo = packageManager.getPackageInfo(packageName, 0)
        } catch (e: PackageManager.NameNotFoundException) {
            e.printStackTrace()
        }

        txtVersion.text     = String.format(getString(R.string.info_version),pInfo?.versionName?: "99.99.99")
        txtVersionCode.text = String.format(getString(R.string.info_version_code), pInfo?.let { "${it.versionCode}" }?: "00000000")
        txtPermissions.text = String.format(getString(R.string.info_premissions),"http://bit.ly/2E3NkWf")
        txtSources.text     = String.format(getString(R.string.info_sources),"https://gitlab.com/jnda/FlashAlert")

        val libs = "<pre> Libraries <ul>" +
                "<li>org.jetbrains.kotlin:kotlin-stdlib-jdk7</li>" +
                "<li>androidx.appcompat:appcompat</li>" +
                "<li>androidx.legacy:legacy-support-v4</li>" +
                "<li>androidx.vectordrawable:vectordrawable</li>" +
                "<li>androidx.preference:preference</li>" +
                "<li>androidx.preference:preference</li>" +
                "<li>com.google.firebase:firebase-core (PlayStore)</li>" +
                "<li>com.crashlytics.sdk.android:crashlytics (PlayStore)</li>" +
                "</ul></pre>"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            txtLibs.text = Html.fromHtml(libs, Html.FROM_HTML_MODE_LEGACY)
        } else {
            txtLibs.text = Html.fromHtml(libs)
        }
    }
}
