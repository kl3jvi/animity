package com.kl3jvi.animity.ui.activities.login

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.browser.customtabs.CustomTabsIntent
import coil.load
import com.kl3jvi.animity.R
import com.kl3jvi.animity.analytics.Analytics
import com.kl3jvi.animity.analytics.logScreen
import com.kl3jvi.animity.data.secrets.Secrets
import com.kl3jvi.animity.databinding.ActivityLoginBinding
import com.kl3jvi.animity.ui.activities.main.MainActivity
import com.kl3jvi.animity.utils.Constants.Companion.showSnack
import com.kl3jvi.animity.utils.drawEdgeToEdge
import com.kl3jvi.animity.utils.padBottomForNavBar
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Signs in with AniList's implicit grant: AniList's page opens in a Custom Tab and redirects back
 * to [redirectUri] with the access token in the URL fragment, so no token exchange (and no client
 * secret) is needed. AniList tokens last a year and can't be refreshed.
 */
@AndroidEntryPoint
class LoginActivity : AppCompatActivity() {
    private val viewModel: LoginViewModel by viewModels()
    private lateinit var binding: ActivityLoginBinding

    @Inject
    lateinit var analytics: Analytics

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (viewModel.hasValidSession()) {
            openMain()
            return
        }

        drawEdgeToEdge()
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        initViews()
        if (savedInstanceState == null) logScreen(analytics, "Login", "LoginActivity")

        when {
            // A redirect that cold-started the app (it was killed while the browser was open).
            savedInstanceState == null && intent?.data != null -> handleRedirect(intent.data)
            intent.getBooleanExtra(EXTRA_SESSION_EXPIRED, false) || viewModel.sessionExpired ->
                showSnack(binding.root, getString(R.string.session_expired))
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleRedirect(intent.data)
    }

    /** Reads AniList's redirect: `…#access_token=…&token_type=Bearer&expires_in=…`, or `?error=…`. */
    private fun handleRedirect(uri: Uri?) {
        if (uri == null || !uri.toString().startsWith(redirectUri)) return
        val fragment = Uri.Builder().encodedQuery(uri.encodedFragment).build()
        val token = fragment.getQueryParameter("access_token")
        if (token.isNullOrEmpty()) {
            // Pressing Deny on AniList's page sends an error back; that needs no message.
            if (uri.getQueryParameter("error") != "access_denied") {
                showSnack(binding.root, getString(R.string.login_failed))
            }
            return
        }
        viewModel.saveSession(token, fragment.getQueryParameter("expires_in")?.toIntOrNull())
        analytics.login()
        openMain()
    }

    private fun openMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun initViews() {
        binding.content.padBottomForNavBar()
        binding.aniListLogin.launchBrowser(authorizationUrl)
        binding.aniListSignUp.launchBrowser(Uri.parse(SIGNUP_URL))
        binding.privacy.launchBrowser(Uri.parse(TERMS_AND_PRIVACY_LINK))
        binding.background.load("https://i.pinimg.com/564x/35/18/24/3518246990b24833add01cd9def99555.jpg")
    }

    /** Opens [uri] in a Custom Tab when the view is clicked. */
    private fun View.launchBrowser(uri: Uri) =
        setOnClickListener {
            CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
                .launchUrl(context, uri)
        }

    companion object {
        /** Set when AniList rejected the stored token mid-session. */
        const val EXTRA_SESSION_EXPIRED = "session_expired"

        val aniListId = Secrets.aniListId
        val redirectUri = Secrets.redirectUri

        private val authorizationUrl: Uri =
            Uri.parse("https://anilist.co/api/v2/oauth/authorize").buildUpon()
                .appendQueryParameter("client_id", aniListId)
                .appendQueryParameter("response_type", "token")
                .build()

        const val SIGNUP_URL = "https://anilist.co/signup"
        const val TERMS_AND_PRIVACY_LINK = "https://anilist.co/terms"
    }
}
