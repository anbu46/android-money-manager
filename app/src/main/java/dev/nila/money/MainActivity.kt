package dev.nila.money

import android.Manifest
import android.content.Intent
import android.net.Uri
import dev.nila.money.capture.Finvu
import android.app.KeyguardManager
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.activity.viewModels
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.luminance
import androidx.core.content.FileProvider
import dev.nila.money.ui.*
import java.io.File
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val model: MoneyModel by viewModels()
    private var challenge: CancellationSignal? = null
    private var authAction = "unlock"
    private val cameraFile get() = File(cacheDir, "receipt/current.jpg")
    private fun cameraUri() = FileProvider.getUriForFile(this, "$packageName.receipts", cameraFile)

    // Register before composition, so an app lock during the system picker cannot lose its result.
    private val photo = registerForActivityResult(OpenDocument()) { uri ->
        if (uri != null) model.scan(uri)
    }
    private val camera = registerForActivityResult(TakePicture()) { saved ->
        if (saved) model.scan(cameraUri()) { cameraFile.delete() } else cameraFile.delete()
    }
    private val backup = registerForActivityResult(CreateDocument("application/json")) {
        if (it != null) model.export(it, false)
    }
    private val csv = registerForActivityResult(CreateDocument("text/csv")) {
        if (it != null) model.export(it, true)
    }
    private val restore = registerForActivityResult(OpenDocument()) {
        if (it != null) model.preview(it)
    }
    fun exportJson() = launchSafely { backup.launch("Nila-${model.nav.today}.json") }
    fun exportCsv() = launchSafely { csv.launch("Nila-activity-${model.nav.today}.csv") }
    fun restoreJson() = launchSafely { restore.launch(arrayOf("*/*")) }
    private val statement = registerForActivityResult(OpenDocument()) { uri ->
        if (uri != null) model.statement(uri)
    }
    private val finvuFile = registerForActivityResult(OpenDocument()) { uri ->
        if (uri != null) model.finvu(uri)
    }
    private val read = registerForActivityResult(RequestPermission()) { granted ->
        if (granted) model.history() else denied()
    }
    private val receive = registerForActivityResult(RequestPermission()) { granted ->
        if (granted) model.automatic(true) else denied()
    }
    private val credential = registerForActivityResult(StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) authenticated()
    }
    private fun denied() = model.showError("SMS access is off or restricted by Android. You can still paste a payment alert or import a CSV.")

    fun choosePhoto() = launchSafely { photo.launch(arrayOf("image/*")) }
    fun chooseFinvu() = launchSafely { finvuFile.launch(arrayOf("*/*")) }
    fun manageFinvu() = openLink(Finvu.CONSENT_PORTAL)
    fun openLink(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (_: android.content.ActivityNotFoundException) {
            model.showError("Open $url in your browser.")
        }
    }
    fun chooseStatement() = launchSafely { statement.launch(arrayOf("*/*")) }
    fun takePhoto() = launchSafely {
        cameraFile.parentFile?.mkdirs()
        cameraFile.delete()
        camera.launch(cameraUri())
    }
    private fun launchSafely(block: () -> Unit) {
        if (model.busy) return
        try { block() } catch (_: Exception) { model.showError("Unable to open the system picker. Try another input method.") }
    }
    fun askSms(history: Boolean) {
        val permission = if (history) Manifest.permission.READ_SMS else Manifest.permission.RECEIVE_SMS
        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
            if (history) model.history() else model.automatic(true)
        } else if (history) read.launch(permission) else receive.launch(permission)
    }

    private fun authenticated() {
        when (authAction) {
            "enable" -> model.setLock(true)
            "disable" -> model.setLock(false)
            else -> model.locked = false
        }
        authAction = "unlock"
    }

    @Suppress("DEPRECATION")
    fun authenticate(action: String = "unlock") {
        if (challenge != null) return
        val guard = getSystemService(KeyguardManager::class.java)
        if (guard?.isDeviceSecure != true) {
            model.showError("Set up a phone PIN, password or pattern in Android settings first.")
            return
        }
        authAction = action
        if (Build.VERSION.SDK_INT < 30) {
            val intent = guard.createConfirmDeviceCredentialIntent("Nila Money", "Use your phone lock to continue.")
            if (intent == null) model.showError("No screen lock available.") else credential.launch(intent)
            return
        }
        val signal = CancellationSignal()
        challenge = signal
        try {
            val prompt = BiometricPrompt.Builder(this).setTitle("Nila Money")
                .setSubtitle("Confirm your identity on this phone")
                .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL)
                .build()
            prompt.authenticate(signal, mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (challenge === signal && !isDestroyed) {
                        challenge = null
                        authenticated()
                    }
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (challenge === signal) challenge = null
                }
            })
        } catch (_: Exception) {
            challenge = null
            val fallback = guard.createConfirmDeviceCredentialIntent("Nila Money", "Confirm your phone lock.")
            if (fallback != null) credential.launch(fallback)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        authAction = savedInstanceState?.getString("authAction") ?: "unlock"
        if (cameraFile.exists() && System.currentTimeMillis() - cameraFile.lastModified() > 3600000L) cameraFile.delete()
        setContent {
            NilaTheme(model.theme) {
                val dark = colors.background.luminance() < .5f
                SideEffect {
                    val bars = if (dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0x55000000)
                    enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
                    if (model.lockEnabled) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
                if (model.locked) UnlockScreen(model) { authenticate() } else NilaApp(model)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("authAction", authAction)
        super.onSaveInstanceState(outState)
    }
    override fun onResume() {
        super.onResume()
        model.nav.refresh(LocalDate.now())
        model.refreshCapture()
    }
    override fun onStop() {
        if (model.lockEnabled && !isChangingConfigurations) model.locked = true
        super.onStop()
    }
    override fun onDestroy() {
        challenge?.cancel()
        challenge = null
        super.onDestroy()
    }
}
