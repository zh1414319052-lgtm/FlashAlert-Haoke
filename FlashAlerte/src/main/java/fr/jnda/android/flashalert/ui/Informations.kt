package fr.jnda.android.flashalert.ui

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.Html
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.databinding.ActivityInformationsBinding
import fr.jnda.android.flashalert.tools.AppLocaleManager
import fr.jnda.android.flashalert.tools.ThemeSelector

import androidx.activity.enableEdgeToEdge
import android.content.Intent
import android.net.Uri
import android.text.method.LinkMovementMethod

class Informations : AppCompatActivity() {

    private lateinit var binding: ActivityInformationsBinding

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityInformationsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.appBar.updatePadding(top = insets.top)
            binding.infoScrollView.updatePadding(bottom = insets.bottom)
            windowInsets
        }

        setSupportActionBar(binding.toolbar)
        delegate.localNightMode = ThemeSelector.getTheme(this.applicationContext)

        var pInfo : PackageInfo? = null
        try {
             pInfo = packageManager.getPackageInfo(packageName, 0)
        } catch (e: PackageManager.NameNotFoundException) {
            e.printStackTrace()
        }
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            val title = getString(R.string.toolbar_info)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                this.title = Html.fromHtml(title, Html.FROM_HTML_MODE_COMPACT)
            } else {
                @Suppress("DEPRECATION")
                this.title = Html.fromHtml(title)
            }
            setHomeButtonEnabled(true)
            setDisplayHomeAsUpEnabled(true)
            setHomeAsUpIndicator(R.drawable.ic_arrow_back_black_24dp)
        }

        binding.txtVersion.text     = String.format(getString(R.string.info_version), pInfo?.versionName ?: "99.99.99")
        binding.txtVersionCode.text = String.format(getString(R.string.info_version_code), pInfo?.let { PackageInfoCompat.getLongVersionCode(pInfo).toString() } ?: "00000000")
        binding.txtPermissions.text = String.format(getString(R.string.info_premissions), "https://gitlab.com/jnda/FlashAlert/blob/master/Permissions.md")
        binding.txtSources.text     = String.format(getString(R.string.info_sources), "https://gitlab.com/jnda/FlashAlert")
        binding.txtChangeLog.text   = String.format(getString(R.string.info_changelog), "https://gitlab.com/jnda/FlashAlert/blob/master/CHANGELOG.md")
        binding.txtIssues.text      = String.format(getString(R.string.info_issues), "https://gitlab.com/jnda/FlashAlert/issues")

        binding.txtPermissions.movementMethod = LinkMovementMethod.getInstance()
        binding.txtSources.movementMethod     = LinkMovementMethod.getInstance()
        binding.txtChangeLog.movementMethod   = LinkMovementMethod.getInstance()
        binding.txtIssues.movementMethod      = LinkMovementMethod.getInstance()

        binding.btnCheckHaokeUpdate.setOnClickListener {
            fr.jnda.android.flashalert.updates.HaokeUpdateController.getInstance().checkManually(
                this,
                object : fr.jnda.android.flashalert.updates.HaokeUpdateController.ManualFeedback {
                    override fun onChecking() {
                        binding.btnCheckHaokeUpdate.isEnabled = false
                        binding.btnCheckHaokeUpdate.text = getString(R.string.haoke_update_checking)
                    }

                    override fun onUpdateDialogShown() {
                        if (isFinishing || isDestroyed) return
                        binding.btnCheckHaokeUpdate.isEnabled = true
                        binding.btnCheckHaokeUpdate.text = getString(R.string.btn_check_haoke_update)
                    }

                    override fun onResultMessage(message: String) {
                        if (isFinishing || isDestroyed) return
                        binding.btnCheckHaokeUpdate.isEnabled = true
                        binding.btnCheckHaokeUpdate.text = getString(R.string.btn_check_haoke_update)
                        com.google.android.material.snackbar.Snackbar.make(
                            binding.root,
                            message,
                            com.google.android.material.snackbar.Snackbar.LENGTH_LONG
                        ).show()
                    }
                }
            )
        }

        binding.btnReportBug.setOnClickListener {
            openUrl("https://gitlab.com/jnda/FlashAlert/-/issues")
        }

        binding.btnDonate.setOnClickListener {
            openUrl("https://liberapay.com/jonda/donate")
        }

        binding.btnHaokeTools.setOnClickListener {
            openUrl("https://haoke.org")
        }
    }

    private fun openUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)
        } catch (e: Exception) {
            android.widget.Toast.makeText(this, R.string.haoke_tools_open_failed, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    override fun onOptionsItemSelected(menuItem: MenuItem): Boolean {
        if (menuItem.itemId == android.R.id.home) {
           finish()
        }
        return super.onOptionsItemSelected(menuItem)
    }
}
