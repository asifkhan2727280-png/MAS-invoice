package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.auth.onGoogleSignInClicked
import com.example.ui.theme.CyanHighlight
import com.example.ui.theme.NavyPrimary
import com.example.util.AppPreferences

@Composable
fun AuthScreen(
    isDarkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onAuthSuccess: () -> Unit,
    onContinueAsGuest: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { AppPreferences(context) }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var emailInput by remember { mutableStateOf(prefs.getRememberedEmail()) }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var rememberMe by remember { mutableStateOf(prefs.isRememberMe()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun triggerCredentialGoogleSignIn() {
        errorMessage = null
        prefs.setRememberMe(rememberMe)
        if (rememberMe && emailInput.isNotBlank()) {
            prefs.setRememberedEmail(emailInput)
        } else if (!rememberMe) {
            prefs.setRememberedEmail("")
        }
        isLoading = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
            },
        )
    }

    val bgGradient = if (isDarkTheme) {
        Brush.linearGradient(
            colors = listOf(Color(0xFF0A1628), Color(0xFF112645), Color(0xFF1A2A52)),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xFFE0F2FE), Color(0xFFF8FAFC), Color(0xFFE0E7FF)),
        )
    }

    val glassCardBg = if (isDarkTheme) {
        Color(0xFF132238).copy(alpha = 0.90f)
    } else {
        Color.White.copy(alpha = 0.92f)
    }
    val glassBorder = if (isDarkTheme) {
        Color(0xFF334155).copy(alpha = 0.75f)
    } else {
        Color.White.copy(alpha = 0.95f)
    }
    val headingColor = if (isDarkTheme) Color(0xFFF8FAFC) else Color(0xFF0F2942)
    val subTextColor = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgGradient)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Soft mesh glow backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (isDarkTheme) Color(0xFF1D4ED8).copy(alpha = 0.22f) else Color(0xFF38BDF8).copy(alpha = 0.24f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.15f, size.height * 0.18f),
                    radius = size.minDimension * 0.55f,
                ),
                center = Offset(size.width * 0.15f, size.height * 0.18f),
                radius = size.minDimension * 0.55f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (isDarkTheme) Color(0xFF4F46E5).copy(alpha = 0.20f) else Color(0xFF6366F1).copy(alpha = 0.18f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.80f),
                    radius = size.minDimension * 0.60f,
                ),
                center = Offset(size.width * 0.88f, size.height * 0.80f),
                radius = size.minDimension * 0.60f,
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar with Theme Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isDarkTheme) Color(0xFF1E293B).copy(alpha = 0.8f) else Color.White.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFF334155) else Color(0xFFBAE6FD)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF0284C7),
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "MAS Portal v2.0 • PKT",
                            style = MaterialTheme.typography.labelMedium,
                            color = headingColor,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isDarkTheme) Color(0xFF1E293B).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFF334155) else Color(0xFFCBD5E1)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                            contentDescription = if (isDarkTheme) "Dark Mode" else "Light Mode",
                            tint = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFF59E0B),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isDarkTheme) "Dark" else "Light",
                            style = MaterialTheme.typography.labelMedium,
                            color = headingColor,
                        )
                        Switch(
                            checked = isDarkTheme,
                            onCheckedChange = onToggleTheme,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF3B82F6),
                                uncheckedThumbColor = NavyPrimary,
                                uncheckedTrackColor = Color(0xFFE0F2FE),
                            ),
                            modifier = Modifier.testTag("login_theme_switch"),
                        )
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                val isSplitScreen = maxWidth >= 720.dp
                if (isSplitScreen) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 1040.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BrandShowcasePane(
                            isDarkTheme = isDarkTheme,
                            headingColor = headingColor,
                            subTextColor = subTextColor,
                            modifier = Modifier.weight(1f),
                        )
                        SignInGlassCard(
                            modifier = Modifier.weight(1.05f),
                            glassCardBg = glassCardBg,
                            glassBorder = glassBorder,
                            headingColor = headingColor,
                            subTextColor = subTextColor,
                            isDarkTheme = isDarkTheme,
                            emailInput = emailInput,
                            onEmailChange = { emailInput = it },
                            passwordInput = passwordInput,
                            onPasswordChange = { passwordInput = it },
                            passwordVisible = passwordVisible,
                            onTogglePassword = { passwordVisible = !passwordVisible },
                            rememberMe = rememberMe,
                            onRememberMeChange = { rememberMe = it },
                            isLoading = isLoading,
                            errorMessage = errorMessage,
                            onSubmitSignIn = ::triggerCredentialGoogleSignIn,
                            onContinueAsGuest = onContinueAsGuest,
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 480.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        SignInGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            glassCardBg = glassCardBg,
                            glassBorder = glassBorder,
                            headingColor = headingColor,
                            subTextColor = subTextColor,
                            isDarkTheme = isDarkTheme,
                            emailInput = emailInput,
                            onEmailChange = { emailInput = it },
                            passwordInput = passwordInput,
                            onPasswordChange = { passwordInput = it },
                            passwordVisible = passwordVisible,
                            onTogglePassword = { passwordVisible = !passwordVisible },
                            rememberMe = rememberMe,
                            onRememberMeChange = { rememberMe = it },
                            isLoading = isLoading,
                            errorMessage = errorMessage,
                            onSubmitSignIn = ::triggerCredentialGoogleSignIn,
                            onContinueAsGuest = onContinueAsGuest,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrandShowcasePane(
    isDarkTheme: Boolean,
    headingColor: Color,
    subTextColor: Color,
    modifier: Modifier = Modifier,
) {
    val tileBg = if (isDarkTheme) Color(0xFF132238).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.76f)
    val tileBorder = if (isDarkTheme) Color(0xFF334155) else Color.White

    Column(
        modifier = modifier.padding(end = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Precision Invoicing for Industrial Engineering",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = headingColor,
        )
        Text(
            text = "Manage PKR invoices, quotations, customer ledgers, instant QR payments, automated email PDFs, and daily Firestore backups from one unified portal.",
            style = MaterialTheme.typography.bodyLarge,
            color = subTextColor,
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ShowcaseTile(
                icon = Icons.Default.Description,
                title = "8 Dynamic A4 Invoice Themes",
                subtitle = "20% 45° watermark, custom fonts & dated advance boxes",
                tileBg = tileBg,
                tileBorder = tileBorder,
                headingColor = headingColor,
                subTextColor = subTextColor,
            )
            ShowcaseTile(
                icon = Icons.Default.QrCode2,
                title = "UPI & Bank QR Payments",
                subtitle = "Embedded scan-to-pay codes on digital invoices & PDFs",
                tileBg = tileBg,
                tileBorder = tileBorder,
                headingColor = headingColor,
                subTextColor = subTextColor,
            )
            ShowcaseTile(
                icon = Icons.Default.Backup,
                title = "Automatic Daily Cloud Backups",
                subtitle = "Firestore snapshot retention + one-click email PDF drafting",
                tileBg = tileBg,
                tileBorder = tileBorder,
                headingColor = headingColor,
                subTextColor = subTextColor,
            )
        }
    }
}

@Composable
private fun ShowcaseTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tileBg: Color,
    tileBorder: Color,
    headingColor: Color,
    subTextColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = tileBg,
        border = BorderStroke(1.dp, tileBorder),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF0284C7), Color(0xFF4F46E5)))
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = headingColor)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = subTextColor)
            }
        }
    }
}

@Composable
private fun SignInGlassCard(
    modifier: Modifier,
    glassCardBg: Color,
    glassBorder: Color,
    headingColor: Color,
    subTextColor: Color,
    isDarkTheme: Boolean,
    emailInput: String,
    onEmailChange: (String) -> Unit,
    passwordInput: String,
    onPasswordChange: (String) -> Unit,
    passwordVisible: Boolean,
    onTogglePassword: () -> Unit,
    rememberMe: Boolean,
    onRememberMeChange: (Boolean) -> Unit,
    isLoading: Boolean,
    errorMessage: String?,
    onSubmitSignIn: () -> Unit,
    onContinueAsGuest: () -> Unit,
) {
    val fieldShape = RoundedCornerShape(14.dp)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Color(0xFF0284C7),
        unfocusedBorderColor = if (isDarkTheme) Color(0xFF334155) else Color(0xFFCBD5E1),
        focusedContainerColor = if (isDarkTheme) Color(0xFF0F172A).copy(alpha = 0.6f) else Color(0xFFF8FAFC),
        unfocusedContainerColor = if (isDarkTheme) Color(0xFF0F172A).copy(alpha = 0.4f) else Color(0xFFF8FAFC),
        focusedTextColor = headingColor,
        unfocusedTextColor = headingColor,
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = glassCardBg,
        border = BorderStroke(1.2.dp, glassBorder),
        shadowElevation = 14.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Prominent MAS Engineering Badge & Title (single 'S')
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF0F2942), Color(0xFF0284C7), Color(0xFF4F46E5)))
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "MAS",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = "ENG.",
                        color = Color(0xFFBAE6FD),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "MAS Engineering",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = headingColor,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Smart Billing & A4 Invoice Management Portal",
                    style = MaterialTheme.typography.bodyMedium,
                    color = subTextColor,
                    textAlign = TextAlign.Center,
                )
            }

            OutlinedTextField(
                value = emailInput,
                onValueChange = onEmailChange,
                label = { Text("Email / Username") },
                placeholder = { Text("owner@masengineering.pk") },
                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = Color(0xFF0284C7)) },
                singleLine = true,
                shape = fieldShape,
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_email_input"),
            )

            OutlinedTextField(
                value = passwordInput,
                onValueChange = onPasswordChange,
                label = { Text("Password / Workspace PIN") },
                placeholder = { Text("Enter passcode or use Google") },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFF0284C7)) },
                trailingIcon = {
                    IconButton(
                        onClick = onTogglePassword,
                        modifier = Modifier.testTag("login_password_visibility_toggle"),
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                            tint = subTextColor,
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                shape = fieldShape,
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_password_input"),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onRememberMeChange(!rememberMe) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = rememberMe,
                        onCheckedChange = onRememberMeChange,
                        colors = CheckboxDefaults.colors(checkedColor = Color(0xFF0284C7)),
                        modifier = Modifier.testTag("login_remember_me_checkbox"),
                    )
                    Text(
                        text = "Remember Me",
                        style = MaterialTheme.typography.bodyMedium,
                        color = headingColor,
                    )
                }
                Text(
                    text = "Google Verified Auth",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF0284C7),
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (errorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // Vibrant gradient "Sign In to Dashboard" primary CTA
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF0284C7), Color(0xFF2563EB), Color(0xFF4F46E5))
                        )
                    )
                    .clickable(enabled = !isLoading, onClick = onSubmitSignIn)
                    .testTag("sign_in_dashboard_button"),
                contentAlignment = Alignment.Center,
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Sign In to Dashboard",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Explicit Google Sign-In & Instant Guest / Demo Mode actions
            OutlinedButton(
                onClick = onSubmitSignIn,
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFF334155) else Color(0xFFCBD5E1)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("google_sign_in_button"),
            ) {
                Text(
                    text = "G",
                    color = Color(0xFF2563EB),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Sign in with Google Account",
                    color = headingColor,
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0))
                Text("OR", style = MaterialTheme.typography.labelSmall, color = subTextColor)
                HorizontalDivider(modifier = Modifier.weight(1f), color = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0))
            }

            Button(
                onClick = onContinueAsGuest,
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFF1F5F9),
                    contentColor = headingColor,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("guest_demo_mode_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.PersonOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Continue as Guest / Demo Mode",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalance,
                    contentDescription = null,
                    tint = CyanHighlight,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Currency: PKR  •  Timezone: Asia/Karachi",
                    style = MaterialTheme.typography.labelSmall,
                    color = subTextColor,
                )
            }
        }
    }
}
