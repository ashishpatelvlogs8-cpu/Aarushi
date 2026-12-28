package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale

private const val AUTH_TAG = "Auth"
private const val OAUTH_WEB_CLIENT_DOMAIN = ".apps." + "googleusercontent.com"

enum class AuthFailureKind {
    MISSING_ACTIVITY,
    MISSING_WEB_CLIENT_ID,
    INVALID_WEB_CLIENT_ID,
    NO_CREDENTIAL,
    CANCELLED,
    DEVELOPER_CONFIG_ERROR,
    PROVIDER_CONFIGURATION,
    UNSUPPORTED,
    NETWORK_ERROR,
    INVALID_ID_TOKEN,
    FIREBASE_INVALID_CREDENTIAL,
    FIREBASE_USER_DISABLED,
    FIREBASE_OPERATION_NOT_ALLOWED,
    FIREBASE_TOO_MANY_REQUESTS,
    UNKNOWN,
}

data class AuthFailure(
    val kind: AuthFailureKind,
    val message: String,
    val technicalDetail: String? = null,
)

sealed interface SessionVerificationResult {
    data class Valid(val user: FirebaseUser) : SessionVerificationResult
    data class OfflineCached(val user: FirebaseUser) : SessionVerificationResult
    data class Invalidated(val reason: String) : SessionVerificationResult
}

/**
 * Safely returns FirebaseAuth when FirebaseApp is initialized, or null if this build
 * is missing Firebase configuration (e.g., google-services.json omitted in CI).
 */
fun getFirebaseAuthOrNull(context: Context? = null): FirebaseAuth? {
    return runCatching {
        if (context != null) {
            val appContext = context.applicationContext ?: context
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                return@runCatching null
            }
        }
        Firebase.auth
    }.onFailure { err ->
        Log.w(AUTH_TAG, "FirebaseAuth unavailable: ${err.javaClass.simpleName}: ${err.message}")
    }.getOrNull()
}

/**
 * Recursively unwraps ContextWrapper instances (such as Compose dialogs or themed wrappers)
 * to locate the host Activity required by Jetpack Credential Manager.
 */
tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun validateWebClientId(rawClientId: String?): Boolean {
    val clean = rawClientId?.trim().orEmpty()
    if (clean.length < 20) return false
    val lower = clean.lowercase(Locale.ROOT)
    if (lower.contains("placeholder") || lower.contains("your_") || lower.contains("replace") || lower.contains("remixed")) {
        return false
    }
    return lower.endsWith(OAUTH_WEB_CLIENT_DOMAIN)
}

fun isLikelyDeveloperConfigError(rawMessage: String?): Boolean {
    val lower = rawMessage?.lowercase(Locale.ROOT).orEmpty()
    if (lower.isBlank()) return false
    return lower.contains("developer console") ||
        lower.contains("developer_error") ||
        lower.contains("10:") ||
        lower.contains("28444") ||
        lower.contains("sha-1") ||
        lower.contains("sha1") ||
        lower.contains("fingerprint") ||
        lower.contains("redirect_uri") ||
        lower.contains("redirect uri") ||
        lower.contains("invalid_client") ||
        lower.contains("invalid client") ||
        lower.contains("client id") ||
        lower.contains("reauth") ||
        lower.contains("not registered") ||
        lower.contains("app_not_authorized") ||
        lower.contains("unregistered")
}

fun classifyAuthFailure(
    error: Throwable,
    isHindi: Boolean,
): AuthFailure {
    val rawDetail = error.message?.trim()?.takeIf { it.isNotBlank() }

    if (error is GetCredentialCancellationException) {
        return if (isLikelyDeveloperConfigError(rawDetail)) {
            AuthFailure(
                kind = AuthFailureKind.DEVELOPER_CONFIG_ERROR,
                message = if (isHindi) {
                    "Google Sign-In कॉन्फ़िगरेशन त्रुटि: इस APK का SHA-1/SHA-256 फ़िंगरप्रिंट या OAuth Client ID Firebase प्रोजेक्ट से मेल नहीं खाता।"
                } else {
                    "Developer configuration error: this APK's SHA-1/SHA-256 fingerprint or OAuth Client ID does not match the Firebase project."
                },
                technicalDetail = rawDetail,
            )
        } else {
            AuthFailure(
                kind = AuthFailureKind.CANCELLED,
                message = if (isHindi) {
                    "Google साइन-इन रद्द कर दिया गया। आगे बढ़ने के लिए अपना Google अकाउंट चुनें।"
                } else {
                    "Google Sign-In was cancelled. Please select a Google account to continue."
                },
                technicalDetail = rawDetail,
            )
        }
    }

    if (error is NoCredentialException) {
        return AuthFailure(
            kind = AuthFailureKind.NO_CREDENTIAL,
            message = if (isHindi) {
                "इस डिवाइस पर कोई उपलब्ध Google अकाउंट नहीं मिला। फोन की Settings में Google अकाउंट जोड़कर दोबारा कोशिश करें।"
            } else {
                "No Google account is available on this device. Add a Google account in device Settings and try again."
            },
            technicalDetail = rawDetail,
        )
    }

    if (error is GetCredentialProviderConfigurationException) {
        return AuthFailure(
            kind = AuthFailureKind.PROVIDER_CONFIGURATION,
            message = if (isHindi) {
                "Google Play Services Credential Manager कॉन्फ़िगरेशन उपलब्ध नहीं है। Google Play Services अपडेट करके फिर से प्रयास करें।"
            } else {
                "Google Play Services Credential Manager is not configured properly on this device. Please update Google Play Services and retry."
            },
            technicalDetail = rawDetail,
        )
    }

    if (error is GetCredentialUnsupportedException) {
        return AuthFailure(
            kind = AuthFailureKind.UNSUPPORTED,
            message = if (isHindi) {
                "यह डिवाइस Credential Manager द्वारा Google Sign-In को सपोर्ट नहीं करता है।"
            } else {
                "This device does not support Credential Manager Google Sign-In."
            },
            technicalDetail = rawDetail,
        )
    }

    if (error is GoogleIdTokenParsingException) {
        return AuthFailure(
            kind = AuthFailureKind.INVALID_ID_TOKEN,
            message = if (isHindi) {
                "Google ID Token मान्य नहीं है। कृपया दोबारा लॉगिन करने का प्रयास करें।"
            } else {
                "Received an invalid Google ID token. Please try signing in again."
            },
            technicalDetail = rawDetail,
        )
    }

    if (error is FirebaseNetworkException) {
        return AuthFailure(
            kind = AuthFailureKind.NETWORK_ERROR,
            message = if (isHindi) {
                "इंटरनेट कनेक्शन नहीं है या नेटवर्क धीमा है। कनेक्शन जाँचकर दोबारा प्रयास करें।"
            } else {
                "Network error while contacting Google/Firebase. Check your internet connection and try again."
            },
            technicalDetail = rawDetail,
        )
    }

    if (error is FirebaseAuthInvalidUserException) {
        return AuthFailure(
            kind = AuthFailureKind.FIREBASE_USER_DISABLED,
            message = if (isHindi) {
                "यह Google अकाउंट निष्क्रिय कर दिया गया है या हटाया जा चुका है।"
            } else {
                "This Google account has been disabled or removed."
            },
            technicalDetail = error.errorCode,
        )
    }

    if (error is FirebaseAuthInvalidCredentialsException) {
        return AuthFailure(
            kind = AuthFailureKind.FIREBASE_INVALID_CREDENTIAL,
            message = if (isHindi) {
                "Google प्रमाणीकरण टोकन अस्वीकार कर दिया गया (OAuth या Firebase कॉन्फ़िगरेशन जाँचें)।"
            } else {
                "Google credential was rejected by Firebase. Please verify OAuth and Firebase configuration."
            },
            technicalDetail = error.errorCode,
        )
    }

    if (error is FirebaseAuthException) {
        return when (error.errorCode) {
            "ERROR_OPERATION_NOT_ALLOWED" -> AuthFailure(
                kind = AuthFailureKind.FIREBASE_OPERATION_NOT_ALLOWED,
                message = if (isHindi) {
                    "Firebase Console में Google Sign-In प्रदाता (Provider) सक्षम नहीं है।"
                } else {
                    "Google Sign-In provider is not enabled in Firebase Authentication."
                },
                technicalDetail = error.errorCode,
            )

            "ERROR_USER_DISABLED" -> AuthFailure(
                kind = AuthFailureKind.FIREBASE_USER_DISABLED,
                message = if (isHindi) {
                    "यह अकाउंट निष्क्रिय कर दिया गया है।"
                } else {
                    "This account has been disabled."
                },
                technicalDetail = error.errorCode,
            )

            "ERROR_TOO_MANY_REQUESTS" -> AuthFailure(
                kind = AuthFailureKind.FIREBASE_TOO_MANY_REQUESTS,
                message = if (isHindi) {
                    "बहुत अधिक प्रयास किए गए। कृपया कुछ देर बाद दोबारा कोशिश करें।"
                } else {
                    "Too many sign-in attempts. Please wait a moment and try again."
                },
                technicalDetail = error.errorCode,
            )

            "ERROR_INVALID_CREDENTIAL",
            "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" -> AuthFailure(
                kind = AuthFailureKind.FIREBASE_INVALID_CREDENTIAL,
                message = if (isHindi) {
                    "Firebase Auth प्रमाणीकरण असफल रहा (${error.errorCode})।"
                } else {
                    "Firebase Authentication failed (${error.errorCode})."
                },
                technicalDetail = rawDetail,
            )

            else -> {
                if (isLikelyDeveloperConfigError(rawDetail) || isLikelyDeveloperConfigError(error.errorCode)) {
                    AuthFailure(
                        kind = AuthFailureKind.DEVELOPER_CONFIG_ERROR,
                        message = if (isHindi) {
                            "OAuth / Firebase कॉन्फ़िगरेशन त्रुटि: ${error.errorCode}"
                        } else {
                            "OAuth / Firebase configuration error: ${error.errorCode}"
                        },
                        technicalDetail = rawDetail,
                    )
                } else {
                    AuthFailure(
                        kind = AuthFailureKind.UNKNOWN,
                        message = if (isHindi) {
                            "Firebase लॉगिन त्रुटि: ${error.localizedMessage ?: error.errorCode}"
                        } else {
                            "Firebase sign-in error: ${error.localizedMessage ?: error.errorCode}"
                        },
                        technicalDetail = error.errorCode,
                    )
                }
            }
        }
    }

    if (isLikelyDeveloperConfigError(rawDetail)) {
        return AuthFailure(
            kind = AuthFailureKind.DEVELOPER_CONFIG_ERROR,
            message = if (isHindi) {
                "Google OAuth कॉन्फ़िगरेशन त्रुटि: SHA-1/SHA-256 फ़िंगरप्रिंट, पैकेज नाम या Web Client ID जाँचें।"
            } else {
                "Google OAuth configuration error: check SHA-1/SHA-256 fingerprint, package name, or Web Client ID."
            },
            technicalDetail = rawDetail,
        )
    }

    return AuthFailure(
        kind = AuthFailureKind.UNKNOWN,
        message = error.localizedMessage?.takeIf { it.isNotBlank() }
            ?: if (isHindi) "Google साइन-इन असफल रहा। कृपया दोबारा कोशिश करें।" else "Google Sign-In failed. Please try again.",
        technicalDetail = rawDetail ?: error.javaClass.simpleName,
    )
}

/**
 * Checks whether the Firebase persisted session is still valid on app reopen.
 * Keeps cached session safely when offline, signs out if user was disabled/deleted.
 */
suspend fun verifyPersistedSession(
    isHindi: Boolean,
    context: Context? = null,
): SessionVerificationResult {
    val auth = getFirebaseAuthOrNull(context)
        ?: return SessionVerificationResult.Invalidated(
            if (isHindi) "Firebase कॉन्फ़िगरेशन उपलब्ध नहीं है।" else "Firebase configuration is unavailable.",
        )
    val user = auth.currentUser
        ?: return SessionVerificationResult.Invalidated(
            if (isHindi) "कोई सक्रिय लॉगिन सत्र नहीं मिला।" else "No active sign-in session found.",
        )

    return try {
        user.reload().await()
        val refreshed = auth.currentUser
        if (refreshed != null && refreshed.uid.isNotBlank()) {
            Log.d(AUTH_TAG, "Persisted Firebase session verified for uid=${refreshed.uid}")
            SessionVerificationResult.Valid(refreshed)
        } else {
            SessionVerificationResult.Invalidated(
                if (isHindi) "आपका लॉगिन सत्र समाप्त हो गया है। कृपया दोबारा साइन इन करें।"
                else "Your sign-in session has expired. Please sign in again.",
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseNetworkException) {
        Log.w(AUTH_TAG, "Offline while validating persisted session; keeping cached user=${user.uid}")
        SessionVerificationResult.OfflineCached(user)
    } catch (e: FirebaseAuthInvalidUserException) {
        Log.w(AUTH_TAG, "Persisted user invalidated (${e.errorCode}); signing out", e)
        withContext(NonCancellable) {
            runCatching { auth.signOut() }
        }
        SessionVerificationResult.Invalidated(
            if (isHindi) "यह अकाउंट निष्क्रिय या हटा दिया गया है। कृपया किसी अन्य Google अकाउंट से साइन इन करें।"
            else "This account is no longer valid. Please sign in with another Google account.",
        )
    } catch (e: FirebaseAuthException) {
        if (e.errorCode in setOf("ERROR_USER_DISABLED", "ERROR_USER_NOT_FOUND", "ERROR_USER_TOKEN_EXPIRED")) {
            Log.w(AUTH_TAG, "Persisted Firebase session expired (${e.errorCode}); signing out", e)
            withContext(NonCancellable) {
                runCatching { auth.signOut() }
            }
            SessionVerificationResult.Invalidated(
                if (isHindi) "आपका लॉगिन सत्र समाप्त हो गया है। कृपया दोबारा Google से लॉगिन करें।"
                else "Your session expired. Please sign in with Google again.",
            )
        } else {
            Log.w(AUTH_TAG, "Non-fatal error while refreshing session (${e.errorCode}); keeping cached user", e)
            SessionVerificationResult.OfflineCached(user)
        }
    } catch (e: Exception) {
        Log.w(AUTH_TAG, "Could not refresh persisted session; keeping cached user", e)
        SessionVerificationResult.OfflineCached(user)
    }
}

fun resolveValidatedWebClientId(
    context: Context,
    isHindi: Boolean,
): Result<String> {
    val resId = context.resources.getIdentifier(
        "default_web_client_id",
        "string",
        context.packageName,
    )
    if (resId == 0) {
        Log.e(AUTH_TAG, "default_web_client_id resource missing")
        return Result.failure(
            IllegalStateException(
                if (isHindi) {
                    "OAuth कॉन्फ़िगरेशन अधूरा है: google-services.json से default_web_client_id नहीं मिला।"
                } else {
                    "OAuth configuration missing: default_web_client_id not found from google-services.json."
                },
            ),
        )
    }
    val rawClientId = try {
        context.getString(resId).trim()
    } catch (e: Exception) {
        Log.e(AUTH_TAG, "default_web_client_id resource unreadable", e)
        return Result.failure(
            IllegalStateException(
                if (isHindi) {
                    "OAuth कॉन्फ़िगरेशन अधूरा है: google-services.json से default_web_client_id नहीं मिला।"
                } else {
                    "OAuth configuration missing: default_web_client_id not found from google-services.json."
                },
            ),
        )
    }
    if (!validateWebClientId(rawClientId)) {
        Log.e(AUTH_TAG, "Invalid default_web_client_id detected (length=${rawClientId.length})")
        return Result.failure(
            IllegalArgumentException(
                if (isHindi) {
                    "अमान्य OAuth Client ID कॉन्फ़िगरेशन। कृपया सही Web Client ID के साथ google-services.json अपडेट करें।"
                } else {
                    "Invalid OAuth Client ID configuration. Please update google-services.json with a valid Web Client ID."
                },
            ),
        )
    }
    return Result.success(rawClientId)
}

/**
 * Silent startup Google sign-in attempt using GetGoogleIdOption (one option per request).
 * Never surfaces intrusive errors on clean devices where no prior authorization exists.
 */
fun attemptAutoSignIn(
    activity: Activity?,
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
) {
    val auth = getFirebaseAuthOrNull(context) ?: run {
        Log.w(AUTH_TAG, "attemptAutoSignIn skipped: FirebaseAuth unavailable")
        onUnauthenticated()
        return
    }
    val existing = auth.currentUser
    if (existing != null && existing.uid.isNotBlank()) {
        onAuthSuccess(existing)
        return
    }
    if (credentialManager == null) {
        Log.w(AUTH_TAG, "attemptAutoSignIn skipped: CredentialManager unavailable")
        onUnauthenticated()
        return
    }
    val hostActivity = activity ?: context.findActivity() ?: run {
        Log.w(AUTH_TAG, "attemptAutoSignIn skipped: no Activity context available")
        onUnauthenticated()
        return
    }
    val clientId = resolveValidatedWebClientId(hostActivity, isHindi = false).getOrNull() ?: run {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(hostActivity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val token = googleCred.idToken
                if (token.isBlank()) {
                    Log.w(AUTH_TAG, "Auto sign-in returned blank ID token")
                    onUnauthenticated()
                    return@launch
                }
                val result = auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null),
                ).await()
                val signedInUser = result.user
                if (signedInUser != null && signedInUser.uid.isNotBlank()) {
                    Log.i(AUTH_TAG, "Auto Google Sign-In succeeded for uid=${signedInUser.uid}")
                    onAuthSuccess(signedInUser)
                } else {
                    onUnauthenticated()
                }
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(AUTH_TAG, "Silent auto sign-in unavailable: ${e.javaClass.simpleName}: ${e.message}")
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Google Sign-In flow via Jetpack Credential Manager using
 * GetSignInWithGoogleOption (strictly one credential option per request).
 * Uses hostActivity explicitly so localized ContextWrapper/ContextImpl never breaks sign-in.
 */
fun onGoogleSignInClicked(
    activity: Activity?,
    context: Context,
    credentialManager: CredentialManager?,
    isHindi: Boolean,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (AuthFailure) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (AuthFailure) -> Unit = {},
) {
    val auth = getFirebaseAuthOrNull(context) ?: run {
        onAuthError(
            AuthFailure(
                kind = AuthFailureKind.PROVIDER_CONFIGURATION,
                message = if (isHindi) {
                    "Firebase कॉन्फ़िगरेशन नहीं मिला। कृपया सही google-services.json के साथ नया APK बनाएं।"
                } else {
                    "Firebase configuration is missing in this build. Please rebuild with google-services.json."
                },
                technicalDetail = "FirebaseApp not initialized",
            ),
        )
        return
    }

    if (credentialManager == null) {
        onAuthError(
            AuthFailure(
                kind = AuthFailureKind.UNSUPPORTED,
                message = if (isHindi) {
                    "इस फोन पर Google Sign-In सेवा (Credential Manager) उपलब्ध नहीं है। Google Play Services अपडेट करें।"
                } else {
                    "Google Credential Manager is unavailable on this device. Please update Google Play Services."
                },
                technicalDetail = "CredentialManager null",
            ),
        )
        return
    }

    val hostActivity = activity ?: context.findActivity() ?: run {
        Log.e(AUTH_TAG, "Google Sign-In aborted: host Activity is null (ctx=${context.javaClass.name})")
        onAuthError(
            AuthFailure(
                kind = AuthFailureKind.MISSING_ACTIVITY,
                message = if (isHindi) {
                    "Google Sign-In स्क्रीन नहीं खुल सकी (Activity context उपलब्ध नहीं है)।"
                } else {
                    "Unable to launch Google Sign-In without an Activity context."
                },
                technicalDetail = context.javaClass.simpleName,
            ),
        )
        return
    }

    val clientIdResult = resolveValidatedWebClientId(hostActivity, isHindi = isHindi)
    val clientId = clientIdResult.getOrElse { err ->
        val kind = if (err is IllegalArgumentException) {
            AuthFailureKind.INVALID_WEB_CLIENT_ID
        } else {
            AuthFailureKind.MISSING_WEB_CLIENT_ID
        }
        onAuthError(
            AuthFailure(
                kind = kind,
                message = err.message ?: "Google Sign-In OAuth configuration missing.",
                technicalDetail = err.javaClass.simpleName,
            ),
        )
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val response = credentialManager.getCredential(hostActivity, request)
            val cred = response.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val idToken = googleCred.idToken
                if (idToken.isBlank()) {
                    Log.e(AUTH_TAG, "Google returned an empty ID token")
                    onAuthError(
                        AuthFailure(
                            kind = AuthFailureKind.INVALID_ID_TOKEN,
                            message = if (isHindi) {
                                "Google से खाली ID Token प्राप्त हुआ। कृपया फिर से प्रयास करें।"
                            } else {
                                "Google returned an empty ID token. Please try again."
                            },
                        ),
                    )
                    return@launch
                }

                val authResult = auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(idToken, null),
                ).await()
                val signedInUser = authResult.user
                if (signedInUser == null || signedInUser.uid.isBlank()) {
                    Log.e(AUTH_TAG, "Firebase signInWithCredential succeeded with null/blank user")
                    onAuthError(
                        AuthFailure(
                            kind = AuthFailureKind.UNKNOWN,
                            message = if (isHindi) {
                                "Firebase से उपयोगकर्ता प्रोफ़ाइल प्राप्त नहीं हुई। कृपया दोबारा प्रयास करें।"
                            } else {
                                "Firebase did not return a valid user account. Please try again."
                            },
                        ),
                    )
                    return@launch
                }
                Log.i(
                    AUTH_TAG,
                    "Google Sign-In verified via Firebase Auth for uid=${signedInUser.uid} emailPresent=${!signedInUser.email.isNullOrBlank()}",
                )
                onAuthSuccess(signedInUser)
            } else {
                Log.e(AUTH_TAG, "Unexpected credential type returned: ${cred.type}")
                onAuthError(
                    AuthFailure(
                        kind = AuthFailureKind.INVALID_ID_TOKEN,
                        message = if (isHindi) {
                            "Google से अप्रत्याशित credential प्रकार मिला (${cred.type})।"
                        } else {
                            "Unexpected credential type returned (${cred.type})."
                        },
                        technicalDetail = cred.type,
                    ),
                )
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            val failure = classifyAuthFailure(e, isHindi = isHindi)
            if (failure.kind == AuthFailureKind.DEVELOPER_CONFIG_ERROR) {
                onAuthError(failure)
            } else {
                onAuthCancelled(failure)
            }
        } catch (e: CancellationException) {
            // Rethrow so LeftCompositionCancellationException on AuthScreen unmount never logs as failure
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed: ${e.javaClass.simpleName}: ${e.message}", e)
            onAuthError(classifyAuthFailure(e, isHindi = isHindi))
        }
    }
}

fun performSignOut(
    credentialManager: CredentialManager?,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager?.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { getFirebaseAuthOrNull()?.signOut() }
                Log.i(AUTH_TAG, "User signed out cleanly from Firebase Auth.")
                onSignOutComplete()
            }
        }
    }
}
