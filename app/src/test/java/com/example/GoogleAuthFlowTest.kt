package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import androidx.test.core.app.ApplicationProvider
import com.example.auth.AuthFailureKind
import com.example.auth.classifyAuthFailure
import com.example.auth.findActivity
import com.example.auth.isLikelyDeveloperConfigError
import com.example.auth.resolveValidatedWebClientId
import com.example.auth.validateWebClientId
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoogleAuthFlowTest {

    @Test
    fun validateWebClientIdAcceptsValidGoogleClientIdAndRejectsInvalidOrPlaceholders() {
        val validSuffix = ".apps." + "googleusercontent.com"
        assertTrue(validateWebClientId("994094405698-abc123def456$validSuffix"))
        assertFalse(validateWebClientId(null))
        assertFalse(validateWebClientId(""))
        assertFalse(validateWebClientId("short-id"))
        assertFalse(validateWebClientId("YOUR_WEB_CLIENT_ID$validSuffix"))
        assertFalse(validateWebClientId("remixed-client-id-123456$validSuffix"))
        assertFalse(validateWebClientId("994094405698-abc123def456.example.com"))
    }

    @Test
    fun generatedDefaultWebClientIdFromGoogleServicesIsValid() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val result = resolveValidatedWebClientId(context, isHindi = false)
        assertTrue("Expected valid default_web_client_id from google-services.json", result.isSuccess)
        assertTrue(validateWebClientId(result.getOrNull()))
    }

    @Test
    fun isLikelyDeveloperConfigErrorDistinguishesOauthMismatchFromPlainCancel() {
        assertTrue(isLikelyDeveloperConfigError("DEVELOPER_ERROR: 10: Developer console is not set up correctly."))
        assertTrue(isLikelyDeveloperConfigError("SHA-1 fingerprint mismatch for package"))
        assertTrue(isLikelyDeveloperConfigError("redirect_uri_mismatch"))
        assertTrue(isLikelyDeveloperConfigError("invalid_client"))
        assertTrue(isLikelyDeveloperConfigError("[28444] Developer console is not set up correctly."))
        assertFalse(isLikelyDeveloperConfigError("activity is cancelled by the user."))
        assertFalse(isLikelyDeveloperConfigError(null))
        assertFalse(isLikelyDeveloperConfigError(""))
    }

    @Test
    fun classifyAuthFailureMapsRealErrorsTruthfullyInHindiAndEnglish() {
        val plainCancel = classifyAuthFailure(
            GetCredentialCancellationException("activity is cancelled by the user."),
            isHindi = true,
        )
        assertEquals(AuthFailureKind.CANCELLED, plainCancel.kind)
        assertTrue(plainCancel.message.contains("रद्द"))

        val shaMismatchCancel = classifyAuthFailure(
            GetCredentialCancellationException("[28444] Developer console is not set up correctly."),
            isHindi = false,
        )
        assertEquals(AuthFailureKind.DEVELOPER_CONFIG_ERROR, shaMismatchCancel.kind)
        assertTrue(shaMismatchCancel.message.contains("SHA-1"))

        val noCred = classifyAuthFailure(NoCredentialException("No credentials available"), isHindi = false)
        assertEquals(AuthFailureKind.NO_CREDENTIAL, noCred.kind)

        val providerErr = classifyAuthFailure(
            GetCredentialProviderConfigurationException("Provider missing"),
            isHindi = false,
        )
        assertEquals(AuthFailureKind.PROVIDER_CONFIGURATION, providerErr.kind)

        val unsupportedErr = classifyAuthFailure(
            GetCredentialUnsupportedException("Unsupported"),
            isHindi = false,
        )
        assertEquals(AuthFailureKind.UNSUPPORTED, unsupportedErr.kind)

        val networkErr = classifyAuthFailure(FirebaseNetworkException("Offline"), isHindi = true)
        assertEquals(AuthFailureKind.NETWORK_ERROR, networkErr.kind)
        assertTrue(networkErr.message.contains("इंटरनेट"))

        val tokenParseErr = classifyAuthFailure(
            GoogleIdTokenParsingException(IllegalArgumentException("Invalid JWT")),
            isHindi = false,
        )
        assertEquals(AuthFailureKind.INVALID_ID_TOKEN, tokenParseErr.kind)

        val invalidCredErr = classifyAuthFailure(
            FirebaseAuthInvalidCredentialsException("ERROR_INVALID_CREDENTIAL", "Bad credential"),
            isHindi = false,
        )
        assertEquals(AuthFailureKind.FIREBASE_INVALID_CREDENTIAL, invalidCredErr.kind)

        val disabledUserErr = classifyAuthFailure(
            FirebaseAuthInvalidUserException("ERROR_USER_DISABLED", "Disabled"),
            isHindi = true,
        )
        assertEquals(AuthFailureKind.FIREBASE_USER_DISABLED, disabledUserErr.kind)

        val opNotAllowedErr = classifyAuthFailure(
            FirebaseAuthException("ERROR_OPERATION_NOT_ALLOWED", "Google disabled"),
            isHindi = false,
        )
        assertEquals(AuthFailureKind.FIREBASE_OPERATION_NOT_ALLOWED, opNotAllowedErr.kind)

        val rateLimitErr = classifyAuthFailure(
            FirebaseAuthException("ERROR_TOO_MANY_REQUESTS", "Slow down"),
            isHindi = false,
        )
        assertEquals(AuthFailureKind.FIREBASE_TOO_MANY_REQUESTS, rateLimitErr.kind)
    }

    @Test
    fun findActivityUnwrapsWrapperAndRevealsLocalizedContextTrap() {
        val nullCtx: Context? = null
        assertNull(nullCtx.findActivity())

        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val wrapped = ContextWrapper(ContextWrapper(activity))
        assertSame(activity, wrapped.findActivity())

        val localizedConfig = Configuration(activity.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("hi-IN"))
        }
        val localizedContext = activity.createConfigurationContext(localizedConfig)
        // Proves why ArushiApp MUST capture hostActivity before overriding LocalContext with localizedContext.
        assertNull(localizedContext.findActivity())
    }
}
