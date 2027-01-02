package com.example.odumonitor.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.odumonitor.R
import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.ui.theme.InstrumentButton
import com.example.odumonitor.ui.theme.InstrumentDivider
import com.example.odumonitor.ui.theme.InstrumentPlate
import com.example.odumonitor.ui.theme.InstrumentTextField
import com.example.odumonitor.ui.theme.signalColor
import com.example.odumonitor.ui.theme.signalContainer

@Composable
internal fun RouterAccessSection(
    isDark: Boolean,
    routerCreds: RouterCredentials,
    isTestingLogin: Boolean,
    loginStatusMessage: String?,
    loginStatusSuccess: Boolean?,
    isRouterLoggedIn: Boolean,
    onRouterCredentialsChanged: (RouterCredentials) -> Unit,
    onTestLogin: (RouterCredentials) -> Unit,
    onForgetCertificatePin: () -> Unit
) {
    var hostInput by remember(routerCreds) { mutableStateOf(routerCreds.host) }
    var usernameInput by remember(routerCreds) { mutableStateOf(routerCreds.username) }
    var passwordInput by remember(routerCreds) { mutableStateOf(routerCreds.password) }
    var isLoginEnabled by remember(routerCreds) { mutableStateOf(routerCreds.isLoginEnabled) }
    var showPassword by remember { mutableStateOf(false) }
    var cooldownSeconds by remember { mutableStateOf(0) }
    var wasTestingLogin by remember { mutableStateOf(false) }

    LaunchedEffect(isTestingLogin, loginStatusSuccess) {
        if (wasTestingLogin && !isTestingLogin && loginStatusSuccess == false) {
            cooldownSeconds = 3
            while (cooldownSeconds > 0) {
                kotlinx.coroutines.delay(1000L)
                cooldownSeconds--
            }
        }
        wasTestingLogin = isTestingLogin
    }

    val isDirty = hostInput.trim() != routerCreds.host.trim() ||
        usernameInput.trim() != routerCreds.username.trim() ||
        passwordInput != routerCreds.password ||
        !routerCreds.isLoginEnabled
    val canSubmitLogin = !isTestingLogin && cooldownSeconds == 0 && (isDirty || !isRouterLoggedIn)

    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionPlateHeader(
                title = stringResource(R.string.settings_router_credentials_title),
                description = stringResource(R.string.settings_router_credentials_desc)
            )

            SettingsToggleRow(
                label = stringResource(R.string.settings_auto_login),
                checked = isLoginEnabled,
                onCheckedChange = {
                    isLoginEnabled = it
                    onRouterCredentialsChanged(
                        routerCreds.copy(
                            host = hostInput,
                            username = usernameInput,
                            password = passwordInput,
                            isLoginEnabled = it
                        )
                    )
                }
            )

            InstrumentDivider()

            InstrumentTextField(
                value = hostInput,
                onValueChange = { hostInput = it },
                label = stringResource(R.string.settings_router_host).uppercase()
            )

            InstrumentTextField(
                value = usernameInput,
                onValueChange = { usernameInput = it },
                label = stringResource(R.string.settings_username).uppercase()
            )

            InstrumentTextField(
                value = passwordInput,
                onValueChange = { passwordInput = it },
                label = stringResource(R.string.settings_password).uppercase(),
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingContent = {
                    IconButton(
                        onClick = { showPassword = !showPassword },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(
                                if (showPassword) R.drawable.ic_visibility_off else R.drawable.ic_visibility
                            ),
                            contentDescription = stringResource(
                                if (showPassword) R.string.settings_hide_password else R.string.settings_show_password
                            ),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )

            InstrumentButton(
                text = when {
                    isTestingLogin -> stringResource(R.string.settings_authenticating)
                    cooldownSeconds > 0 -> stringResource(R.string.settings_login_cooldown, cooldownSeconds)
                    !isDirty && isRouterLoggedIn -> stringResource(R.string.settings_signed_in)
                    else -> stringResource(R.string.settings_save_and_test_login)
                },
                enabled = canSubmitLogin,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    isLoginEnabled = true
                    onTestLogin(
                        RouterCredentials(
                            host = hostInput,
                            username = usernameInput,
                            password = passwordInput,
                            isLoginEnabled = true
                        )
                    )
                }
            )

            if (loginStatusMessage != null) {
                val level = if (loginStatusSuccess == true) 0 else 2
                val bannerShape = RoundedCornerShape(8.dp)
                val bannerFg = signalColor(level, isDark)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(bannerShape)
                        .background(signalContainer(level, isDark), bannerShape)
                        .border(1.dp, bannerFg.copy(alpha = 0.25f), bannerShape)
                        .padding(12.dp)
                ) {
                    Text(
                        text = loginStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = bannerFg,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }

    InstrumentPlate(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionPlateHeader(
                title = stringResource(R.string.settings_tls_title),
                description = stringResource(R.string.settings_tls_desc)
            )
            InstrumentButton(
                text = stringResource(R.string.settings_forget_certificate),
                filled = false,
                modifier = Modifier.fillMaxWidth(),
                onClick = onForgetCertificatePin
            )
            Text(
                text = stringResource(R.string.settings_forget_certificate_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
