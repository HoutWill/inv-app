package com.example.inventoryapp.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.R
import com.example.inventoryapp.data.local.entity.UserEntity
import com.example.inventoryapp.data.local.entity.UserRole
import com.example.inventoryapp.ui.theme.InventoryAppTheme
import com.example.inventoryapp.ui.theme.AppLightSurface
import com.example.inventoryapp.ui.theme.AppPrimaryLight
import com.example.inventoryapp.ui.theme.AppPrimaryContainer
import com.example.inventoryapp.ui.theme.AppPrimary
import com.example.inventoryapp.ui.theme.AppRose
import com.example.inventoryapp.ui.theme.AppTextPrimaryLight
import com.example.inventoryapp.ui.theme.AppTextSecondaryLight
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onLoginSuccess: (UserEntity) -> Unit,
    onNavigateToSignUp: () -> Unit,
    onNavigateToResetPassword: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { error ->
            snackbarHostState.showSnackbar(error)
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = AppLightSurface
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
        ) {
            AuthTopBar(onBack = onBack)

            Spacer(Modifier.height(8.dp))
            AuthLogoHeader()

            Spacer(Modifier.height(28.dp))
            Text(
                text = "Welcome Back",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = AppTextPrimaryLight
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "to Inventory App",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = AppPrimary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Login to your account.",
                fontSize = 14.sp,
                color = AppTextSecondaryLight
            )

            Spacer(Modifier.height(28.dp))

            AuthTextField(
                value = email,
                onValueChange = { email = it },
                label = "Email Address",
                placeholder = "yourname@domain.com",
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                )
            )

            Spacer(Modifier.height(16.dp))

            AuthTextField(
                value = password,
                onValueChange = { password = it },
                label = "Password",
                isPassword = true,
                passwordVisible = passwordVisible,
                onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        if (email.isNotBlank() && password.isNotBlank()) {
                            viewModel.login(email, password, onLoginSuccess)
                        }
                    }
                )
            )

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = "Forgot Password?",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AppPrimary,
                    modifier = Modifier.clickable { onNavigateToResetPassword() }
                )
            }

            Spacer(Modifier.height(28.dp))

            val isFormValid = email.isNotBlank() && password.isNotBlank()

            AuthPrimaryButton(
                text = "Login",
                enabled = isFormValid,
                isLoading = uiState.isLoading,
                onClick = {
                    focusManager.clearFocus()
                    viewModel.login(email, password, onLoginSuccess)
                }
            )

            Spacer(Modifier.height(20.dp))

            // Easy Quick Demo Login Card (1-Tap Middleman vs Supplier Portal Access)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFFF4F4F0),
                border = BorderStroke(1.dp, Color(0xFFE5E5DF)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "EASY DEMO QUICK LOGIN",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppTextSecondaryLight,
                        letterSpacing = 0.8.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Middleman Button
                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                viewModel.demoLogin(UserRole.OWNER, onLoginSuccess)
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF141413),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Text("🏬 Middleman", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }

                        // Supplier Button
                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                viewModel.demoLogin(UserRole.SUPPLIER, onLoginSuccess)
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppPrimary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Text("🚚 Supplier", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            AuthOrDivider()

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SocialAuthButton(
                    painter = painterResource(R.drawable.ic_google_logo),
                    onClick = {
                        scope.launch {
                            snackbarHostState.showSnackbar("Google sign-in coming soon in cloud sync update")
                        }
                    }
                )
                Spacer(Modifier.width(16.dp))
                SocialAuthButton(
                    painter = painterResource(R.drawable.ic_apple_logo),
                    onClick = {
                        scope.launch {
                            snackbarHostState.showSnackbar("Apple sign-in coming soon")
                        }
                    }
                )
                Spacer(Modifier.width(16.dp))
                SocialAuthButton(
                    text = "SSO",
                    onClick = {
                        scope.launch {
                            snackbarHostState.showSnackbar("Enterprise SSO coming soon")
                        }
                    }
                )
            }

            Spacer(Modifier.height(40.dp))

            AuthBottomLink(
                promptText = "New here?",
                actionText = "Create an account.",
                onActionClick = onNavigateToSignUp
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}
