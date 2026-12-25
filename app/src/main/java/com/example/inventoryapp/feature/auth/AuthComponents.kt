package com.example.inventoryapp.feature.auth
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.R
import com.example.inventoryapp.core.theme.AppDarkCard
import com.example.inventoryapp.core.theme.AppDarkOutline
import com.example.inventoryapp.core.theme.AppLightOutline
import com.example.inventoryapp.core.theme.AppLightSurface
import com.example.inventoryapp.core.theme.AppPrimary
import com.example.inventoryapp.core.theme.AppPrimaryLight
import com.example.inventoryapp.core.theme.AppTextPrimaryDark
import com.example.inventoryapp.core.theme.AppTextPrimaryLight
import com.example.inventoryapp.core.theme.AppTextSecondaryDark
import com.example.inventoryapp.core.theme.AppTextSecondaryLight

@Composable
fun AuthTopBar(
    onBack: (() -> Unit)? = null,
    isDarkTheme: Boolean = isSystemInDarkTheme(),
    modifier: Modifier = Modifier
) {
    val iconTint = if (isDarkTheme) AppTextPrimaryDark else AppTextPrimaryLight
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = iconTint
                )
            }
        }
    }
}

@Composable
fun AuthLogoHeader(
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(R.drawable.ic_app_logo),
        contentDescription = "App Logo",
        modifier = modifier.size(52.dp)
    )
}

@Composable
fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = label,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePasswordVisibility: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    enabled: Boolean = true,
    isDarkTheme: Boolean = isSystemInDarkTheme()
) {
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else AppTextPrimaryLight
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else AppTextSecondaryLight
    val borderCol = if (isDarkTheme) AppDarkOutline else AppLightOutline
    val containerCol = if (isDarkTheme) AppDarkCard else AppLightSurface

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 13.sp) },
        placeholder = { Text(placeholder, fontSize = 14.sp, color = textSecondary.copy(alpha = 0.65f)) },
        singleLine = true,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        trailingIcon = if (isPassword && onTogglePasswordVisibility != null) {
            {
                IconButton(
                    onClick = onTogglePasswordVisibility,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                        tint = textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else null,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AppPrimary,
            unfocusedBorderColor = borderCol,
            focusedLabelColor = if (isDarkTheme) AppPrimaryLight else AppPrimary,
            unfocusedLabelColor = textSecondary,
            focusedTextColor = textPrimary,
            unfocusedTextColor = textPrimary,
            disabledTextColor = textSecondary,
            cursorColor = AppPrimary,
            focusedContainerColor = containerCol,
            unfocusedContainerColor = containerCol,
            disabledContainerColor = containerCol.copy(alpha = 0.6f)
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun AuthPrimaryButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = AppPrimary,
            contentColor = Color.White,
            disabledContainerColor = AppPrimary.copy(alpha = 0.35f),
            disabledContentColor = Color.White.copy(alpha = 0.7f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Text(
                text = text,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun AuthOrDivider(
    text: String = "Or continue with",
    isDarkTheme: Boolean = isSystemInDarkTheme(),
    modifier: Modifier = Modifier
) {
    val lineCol = if (isDarkTheme) AppDarkOutline else AppLightOutline
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else AppTextSecondaryLight
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = lineCol
        )
        Text(
            text = text,
            fontSize = 12.sp,
            color = textSecondary,
            modifier = Modifier.padding(horizontal = 14.dp)
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = lineCol
        )
    }
}

@Composable
fun SocialAuthButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    painter: Painter? = null,
    text: String? = null,
    isDarkTheme: Boolean = isSystemInDarkTheme()
) {
    val surfaceCol = if (isDarkTheme) AppDarkCard else AppLightSurface
    val borderCol = if (isDarkTheme) AppDarkOutline else AppLightOutline
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else AppTextPrimaryLight
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = surfaceCol,
        border = BorderStroke(1.dp, borderCol),
        shadowElevation = 0.dp,
        modifier = modifier
            .height(48.dp)
            .width(60.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (painter != null) {
                Image(
                    painter = painter,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
            } else if (text != null) {
                Text(
                    text = text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = textPrimary
                )
            }
        }
    }
}

@Composable
fun AuthBottomLink(
    promptText: String,
    actionText: String,
    onActionClick: () -> Unit,
    isDarkTheme: Boolean = isSystemInDarkTheme(),
    modifier: Modifier = Modifier
) {
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else AppTextSecondaryLight
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = promptText,
            fontSize = 13.sp,
            color = textSecondary
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = actionText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (isDarkTheme) AppPrimaryLight else AppPrimary,
            modifier = Modifier.clickable { onActionClick() }
        )
    }
}
