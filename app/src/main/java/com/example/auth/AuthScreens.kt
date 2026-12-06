package com.example.auth

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.i18n.AppLanguage
import com.example.i18n.AppStrings
import com.example.ui.components.ErrorBanner
import com.example.ui.theme.AlexIndigo
import com.example.ui.theme.AlexIndigoDeep
import com.example.ui.theme.AlexTealDeep
import kotlinx.coroutines.CoroutineScope

enum class AuthFlowScreenState {
    WELCOME,
    LOGIN,
    REGISTER,
    FORGOT_PASSWORD,
    VERIFY_EMAIL
}

typealias GoogleSignInLauncher = (
    context: Context,
    scope: CoroutineScope,
    onTokenReceived: (String) -> Unit,
    onCancelled: () -> Unit,
    onError: (String) -> Unit,
) -> Unit

private fun defaultGoogleSignInLauncher(credentialManagerLazy: Lazy<CredentialManager?>): GoogleSignInLauncher =
    { context, scope, onTokenReceived, onCancelled, onError ->
        requestGoogleIdToken(
            context = context,
            credentialManager = credentialManagerLazy.value,
            scope = scope,
            onTokenReceived = onTokenReceived,
            onAuthCancelled = onCancelled,
            onAuthError = onError,
        )
    }

@Composable
fun AuthFlowContainer(
    authViewModel: AuthViewModel,
    strings: AppStrings,
    onToggleLanguage: () -> Unit,
    onAuthSuccess: () -> Unit,
    googleSignInLauncher: GoogleSignInLauncher? = null,
) {
    val context = LocalContext.current
    val credentialManagerLazy = remember(context) {
        lazy(LazyThreadSafetyMode.NONE) {
            runCatching { CredentialManager.create(context) }.getOrNull()
        }
    }
    val resolvedLauncher = remember(googleSignInLauncher, credentialManagerLazy) {
        googleSignInLauncher ?: defaultGoogleSignInLauncher(credentialManagerLazy)
    }

    val currentUser by authViewModel.currentUser.collectAsStateWithLifecycle()
    val isEmailVerified by authViewModel.isEmailVerified.collectAsStateWithLifecycle()
    val isGoogleUser = currentUser?.providerData?.any { it.providerId == "google.com" } == true
    val isVerifiedOrGoogle = currentUser != null && (isEmailVerified || isGoogleUser)

    LaunchedEffect(isVerifiedOrGoogle) {
        if (isVerifiedOrGoogle) {
            onAuthSuccess()
        }
    }

    var screenState by remember { mutableStateOf(AuthFlowScreenState.WELCOME) }

    fun navigateTo(target: AuthFlowScreenState) {
        authViewModel.clearMessages()
        screenState = target
    }

    // If user is logged in via email/password and email is not verified yet, force verify screen
    val activeScreen = if (currentUser != null && !isVerifiedOrGoogle) {
        AuthFlowScreenState.VERIFY_EMAIL
    } else {
        screenState
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        when (activeScreen) {
            AuthFlowScreenState.WELCOME -> AuthWelcomeScreen(
                strings = strings,
                authViewModel = authViewModel,
                onToggleLanguage = onToggleLanguage,
                onNavigateToLogin = { navigateTo(AuthFlowScreenState.LOGIN) },
                onNavigateToRegister = { navigateTo(AuthFlowScreenState.REGISTER) },
                googleSignInLauncher = resolvedLauncher,
            )
            AuthFlowScreenState.LOGIN -> {
                BackHandler { navigateTo(AuthFlowScreenState.WELCOME) }
                AuthLoginScreen(
                    strings = strings,
                    authViewModel = authViewModel,
                    onBack = { navigateTo(AuthFlowScreenState.WELCOME) },
                    onNavigateToRegister = { navigateTo(AuthFlowScreenState.REGISTER) },
                    onNavigateToForgot = { navigateTo(AuthFlowScreenState.FORGOT_PASSWORD) },
                    googleSignInLauncher = resolvedLauncher,
                )
            }
            AuthFlowScreenState.REGISTER -> {
                BackHandler { navigateTo(AuthFlowScreenState.WELCOME) }
                AuthRegisterScreen(
                    strings = strings,
                    authViewModel = authViewModel,
                    onBack = { navigateTo(AuthFlowScreenState.WELCOME) },
                    onNavigateToLogin = { navigateTo(AuthFlowScreenState.LOGIN) },
                )
            }
            AuthFlowScreenState.FORGOT_PASSWORD -> {
                BackHandler { navigateTo(AuthFlowScreenState.LOGIN) }
                AuthForgotPasswordScreen(
                    strings = strings,
                    authViewModel = authViewModel,
                    onBack = { navigateTo(AuthFlowScreenState.LOGIN) },
                )
            }
            AuthFlowScreenState.VERIFY_EMAIL -> AuthVerifyEmailScreen(
                strings = strings,
                authViewModel = authViewModel,
            )
        }
    }
}

@Composable
fun AuthWelcomeScreen(
    strings: AppStrings,
    authViewModel: AuthViewModel,
    onToggleLanguage: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToRegister: () -> Unit,
    googleSignInLauncher: GoogleSignInLauncher? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManagerLazy = remember(context) {
        lazy(LazyThreadSafetyMode.NONE) {
            runCatching { CredentialManager.create(context) }.getOrNull()
        }
    }
    val resolvedLauncher = remember(googleSignInLauncher, credentialManagerLazy) {
        googleSignInLauncher ?: defaultGoogleSignInLauncher(credentialManagerLazy)
    }

    val isLoading by authViewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by authViewModel.errorMessage.collectAsStateWithLifecycle()
    val successMessage by authViewModel.successMessage.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .widthIn(max = 620.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Top bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AsyncImage(
                    model = R.drawable.ic_launcher_art,
                    contentDescription = strings.appName,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop,
                )
                Column {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = strings.tagline,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            FilledTonalButton(
                onClick = onToggleLanguage,
                modifier = Modifier.testTag("welcome_language_toggle"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = strings.switchLanguageLabel,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.switchLanguageLabel)
            }
        }

        // Hero Card
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = AlexIndigoDeep),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        ) {
            Column {
                AsyncImage(
                    model = R.drawable.img_hero_reverse_gap,
                    contentDescription = strings.heroHeadline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(AlexIndigo, AlexIndigoDeep, AlexTealDeep)
                            )
                        )
                        .padding(20.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (strings.language == AppLanguage.ARABIC)
                                "تعلم المفهوم المفقود. حل السؤال الأصلي."
                            else
                                "Learn the missing concept. Solve the original question.",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = strings.heroSubhead,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        // Continue with Google Button
                        Button(
                            onClick = {
                                authViewModel.setAuthLoading(true)
                                resolvedLauncher(
                                    context,
                                    scope,
                                    { token -> authViewModel.signInWithGoogleIdToken(token) },
                                    { authViewModel.setAuthLoading(false) },
                                    { msg -> authViewModel.setAuthError(msg) },
                                )
                            },
                            enabled = !isLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = AlexIndigoDeep,
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("google_sign_in_button"),
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = AlexIndigoDeep,
                                    strokeWidth = 2.5.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (strings.language == AppLanguage.ARABIC) "المتابعة بواسطة Google" else "Continue with Google",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }

                        // Sign in with Email Button
                        OutlinedButton(
                            onClick = onNavigateToLogin,
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("navigate_to_login_button"),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Email,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (strings.language == AppLanguage.ARABIC) "تسجيل الدخول بالبريد" else "Sign in with Email",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }

                        // Create Account Button
                        TextButton(
                            onClick = onNavigateToRegister,
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("navigate_to_register_button"),
                        ) {
                            Text(
                                text = if (strings.language == AppLanguage.ARABIC) "إنشاء حساب جديد" else "Create Account",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            ErrorBanner(
                title = strings.authErrorPrefix,
                message = errorMessage.orEmpty(),
                onDismiss = { authViewModel.clearMessages() },
            )
        }
        if (!successMessage.isNullOrBlank()) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    text = successMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}

@Composable
fun AuthLoginScreen(
    strings: AppStrings,
    authViewModel: AuthViewModel,
    onBack: () -> Unit,
    onNavigateToRegister: () -> Unit,
    onNavigateToForgot: () -> Unit,
    googleSignInLauncher: GoogleSignInLauncher? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManagerLazy = remember(context) {
        lazy(LazyThreadSafetyMode.NONE) {
            runCatching { CredentialManager.create(context) }.getOrNull()
        }
    }
    val resolvedLauncher = remember(googleSignInLauncher, credentialManagerLazy) {
        googleSignInLauncher ?: defaultGoogleSignInLauncher(credentialManagerLazy)
    }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    val isLoading by authViewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by authViewModel.errorMessage.collectAsStateWithLifecycle()
    val successMessage by authViewModel.successMessage.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .widthIn(max = 500.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.backLabel)
            }
            Text(
                text = if (strings.language == AppLanguage.ARABIC) "تسجيل الدخول" else "Sign In",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }

        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(if (strings.language == AppLanguage.ARABIC) "البريد الإلكتروني" else "Email") },
                    leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth().testTag("login_email_input"),
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (strings.language == AppLanguage.ARABIC) "كلمة المرور" else "Password") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(
                            onClick = { passwordVisible = !passwordVisible },
                            modifier = Modifier.testTag("login_password_visibility_toggle"),
                        ) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (strings.language == AppLanguage.ARABIC) "إظهار أو إخفاء كلمة المرور" else "Toggle password visibility",
                            )
                        }
                    },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth().testTag("login_password_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onNavigateToForgot, modifier = Modifier.testTag("forgot_password_link")) {
                        Text(if (strings.language == AppLanguage.ARABIC) "نسيت كلمة المرور؟" else "Forgot Password?")
                    }
                }

                Button(
                    onClick = { authViewModel.signIn(email.trim(), password) },
                    enabled = !isLoading && email.isNotBlank() && password.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("login_submit_button"),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White)
                    } else {
                        Text(if (strings.language == AppLanguage.ARABIC) "تسجيل الدخول" else "Sign In")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                OutlinedButton(
                    onClick = {
                        authViewModel.setAuthLoading(true)
                        resolvedLauncher(
                            context,
                            scope,
                            { token -> authViewModel.signInWithGoogleIdToken(token) },
                            { authViewModel.setAuthLoading(false) },
                            { msg -> authViewModel.setAuthError(msg) },
                        )
                    },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("login_google_sign_in_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (strings.language == AppLanguage.ARABIC) "المتابعة بواسطة Google" else "Continue with Google",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (strings.language == AppLanguage.ARABIC) "ليس لديك حساب؟" else "Don't have an account?")
                    TextButton(onClick = onNavigateToRegister, modifier = Modifier.testTag("navigate_to_register_button")) {
                        Text(if (strings.language == AppLanguage.ARABIC) "أنشئ حساباً" else "Register")
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            ErrorBanner(title = strings.authErrorPrefix, message = errorMessage.orEmpty(), onDismiss = { authViewModel.clearMessages() })
        }
        if (!successMessage.isNullOrBlank()) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    text = successMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}

@Composable
fun AuthRegisterScreen(
    strings: AppStrings,
    authViewModel: AuthViewModel,
    onBack: () -> Unit,
    onNavigateToLogin: () -> Unit,
) {
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    val isLoading by authViewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by authViewModel.errorMessage.collectAsStateWithLifecycle()
    val successMessage by authViewModel.successMessage.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .widthIn(max = 500.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.backLabel)
            }
            Text(
                text = if (strings.language == AppLanguage.ARABIC) "إنشاء حساب جديد" else "Create Account",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }

        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text(if (strings.language == AppLanguage.ARABIC) "الاسم الكامل" else "Full Name") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("register_name_input"),
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(if (strings.language == AppLanguage.ARABIC) "البريد الإلكتروني" else "Email") },
                    leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth().testTag("register_email_input"),
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (strings.language == AppLanguage.ARABIC) "كلمة المرور" else "Password") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(
                            onClick = { passwordVisible = !passwordVisible },
                            modifier = Modifier.testTag("register_password_visibility_toggle"),
                        ) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (strings.language == AppLanguage.ARABIC) "إظهار أو إخفاء كلمة المرور" else "Toggle password visibility",
                            )
                        }
                    },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth().testTag("register_password_input"),
                )

                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text(if (strings.language == AppLanguage.ARABIC) "تأكيد كلمة المرور" else "Confirm Password") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth().testTag("register_confirm_password_input"),
                )

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = {
                        if (password != confirmPassword) {
                            authViewModel.setAuthError(
                                if (strings.language == AppLanguage.ARABIC)
                                    "كلمتا المرور غير متطابقتين."
                                else
                                    "Passwords do not match."
                            )
                            return@Button
                        }
                        if (password.length < 6) {
                            authViewModel.setAuthError(
                                if (strings.language == AppLanguage.ARABIC)
                                    "يجب أن تكون كلمة المرور ٦ أحرف على الأقل."
                                else
                                    "Password must be at least 6 characters."
                            )
                            return@Button
                        }
                        authViewModel.signUp(email.trim(), password, fullName.trim())
                    },
                    enabled = !isLoading && email.isNotBlank() && password.isNotBlank() && fullName.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("register_submit_button"),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White)
                    } else {
                        Text(if (strings.language == AppLanguage.ARABIC) "إنشاء الحساب" else "Create Account")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (strings.language == AppLanguage.ARABIC) "لديك حساب بالفعل؟" else "Already have an account?")
                    TextButton(onClick = onNavigateToLogin, modifier = Modifier.testTag("navigate_to_login_button")) {
                        Text(if (strings.language == AppLanguage.ARABIC) "تسجيل الدخول" else "Sign In")
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            ErrorBanner(title = strings.authErrorPrefix, message = errorMessage.orEmpty(), onDismiss = { authViewModel.clearMessages() })
        }
        if (!successMessage.isNullOrBlank()) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    text = successMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}

@Composable
fun AuthVerifyEmailScreen(
    strings: AppStrings,
    authViewModel: AuthViewModel,
) {
    val isLoading by authViewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by authViewModel.errorMessage.collectAsStateWithLifecycle()
    val successMessage by authViewModel.successMessage.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .widthIn(max = 500.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Email,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp),
                )
                Text(
                    text = if (strings.language == AppLanguage.ARABIC) "تحقق من بريدك الإلكتروني" else "Verify Your Email",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (strings.language == AppLanguage.ARABIC)
                        "لقد أرسلنا رابط تحقق إلى بريدك الإلكتروني. يرجى الضغط على الرابط في رسالتك ثم النقر على زر التحقق أدناه."
                    else
                        "We have sent a verification link to your email. Please click the link in your email and then tap the check button below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Button(
                    onClick = { authViewModel.checkVerificationStatus() },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("check_verification_button"),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (strings.language == AppLanguage.ARABIC) "لقد تحققت من بريدي" else "I Have Verified My Email")
                    }
                }

                OutlinedButton(
                    onClick = { authViewModel.sendEmailVerification() },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("resend_verification_button"),
                ) {
                    Text(if (strings.language == AppLanguage.ARABIC) "إعادة إرسال البريد" else "Resend Verification Email")
                }

                TextButton(
                    onClick = { authViewModel.signOut() },
                    modifier = Modifier.testTag("auth_sign_out_button"),
                ) {
                    Text(
                        text = if (strings.language == AppLanguage.ARABIC) "تسجيل الخروج" else "Sign Out",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            ErrorBanner(title = strings.authErrorPrefix, message = errorMessage.orEmpty(), onDismiss = { authViewModel.clearMessages() })
        }
        if (!successMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    text = successMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}

@Composable
fun AuthForgotPasswordScreen(
    strings: AppStrings,
    authViewModel: AuthViewModel,
    onBack: () -> Unit,
) {
    var email by remember { mutableStateOf("") }
    val isLoading by authViewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by authViewModel.errorMessage.collectAsStateWithLifecycle()
    val successMessage by authViewModel.successMessage.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .widthIn(max = 500.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.backLabel)
            }
            Text(
                text = if (strings.language == AppLanguage.ARABIC) "إعادة تعيين كلمة المرور" else "Reset Password",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }

        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = if (strings.language == AppLanguage.ARABIC)
                        "أدخل بريدك الإلكتروني المسجل وسنرسل لك رابطاً لإعادة تعيين كلمة المرور."
                    else
                        "Enter your registered email address and we will send you a link to reset your password.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(if (strings.language == AppLanguage.ARABIC) "البريد الإلكتروني" else "Email") },
                    leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth().testTag("forgot_email_input"),
                )

                Button(
                    onClick = { authViewModel.sendPasswordReset(email.trim()) },
                    enabled = !isLoading && email.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("forgot_submit_button"),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White)
                    } else {
                        Text(if (strings.language == AppLanguage.ARABIC) "إرسال رابط الإعادة" else "Send Reset Link")
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            ErrorBanner(title = strings.authErrorPrefix, message = errorMessage.orEmpty(), onDismiss = { authViewModel.clearMessages() })
        }
        if (!successMessage.isNullOrBlank()) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    text = successMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}

