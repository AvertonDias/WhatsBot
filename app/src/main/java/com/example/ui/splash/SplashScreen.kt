package com.example.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.auth.AuthViewModel
import com.example.ui.theme.LabCyanAccent
import com.example.ui.theme.LabDarkBackground
import com.example.ui.theme.LabMintAccent
import com.example.ui.theme.LabTealDark
import com.example.ui.theme.LabTealPrimary
import com.example.ui.theme.StatusGreen
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun SplashScreen(
    authViewModel: AuthViewModel,
    onAuthChecked: (isLoggedIn: Boolean) -> Unit
) {
    val context = LocalContext.current
    // Animações de entrada: Deslizamento de baixo para cima (Slide-Up) e Fade Suave
    val alphaAnim = remember { Animatable(0f) }
    val offsetYAnim = remember { Animatable(80f) }
    val scaleAnim = remember { Animatable(0.85f) }

    // Pulso sutil no halo luminoso ao redor do logo
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_pulse"
    )

    LaunchedEffect(Unit) {
        // Dispara as animações de entrada
        val animJob = async {
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 450, easing = LinearOutSlowInEasing)
            )
        }
        val slideJob = async {
            offsetYAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing)
            )
        }
        val scaleJob = async {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing)
            )
        }

        // Checagem de autenticação assíncrona com timeout de segurança de 2.5s
        val authJob = async {
            val isLogged = withTimeoutOrNull(2500L) {
                authViewModel.checkAuthStatus(context)
            } ?: false
            isLogged
        }

        // Aguarda animação de entrada + tempo mínimo agradável (600ms) para não piscar
        animJob.await()
        slideJob.await()
        scaleJob.await()
        delay(200L)

        val loggedIn = authJob.await()
        onAuthChecked(loggedIn)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        LabDarkBackground,
                        Color(0xFF091420),
                        LabDarkBackground
                    )
                )
            )
            .testTag("splash_screen_container"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .offset { IntOffset(0, offsetYAnim.value.dp.roundToPx()) }
                .alpha(alphaAnim.value)
                .scale(scaleAnim.value)
                .padding(24.dp)
        ) {
            // Emblema com logo animado e anel gradiente esmeralda
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(130.dp)
            ) {
                // Halo de brilho pulsante no fundo
                Box(
                    modifier = Modifier
                        .size(126.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    LabTealPrimary.copy(alpha = 0.35f),
                                    LabCyanAccent.copy(alpha = 0.15f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Círculo principal do logotipo com gradiente
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    LabTealPrimary,
                                    LabTealDark,
                                    Color(0xFF064E3B)
                                )
                            )
                        )
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(LabMintAccent, LabCyanAccent)
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SmartToy,
                        contentDescription = "Logo WhatsBot",
                        tint = Color.White,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("splash_logo_icon")
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Nome do App com tipografia marcante
            Text(
                text = "WhatsBot",
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                letterSpacing = 1.sp,
                modifier = Modifier.testTag("splash_app_title")
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Subtítulo descritivo elegante
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(StatusGreen)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Automação Inteligente de Mensagens",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.7f),
                    letterSpacing = 0.5.sp
                )
            }

            Spacer(modifier = Modifier.height(36.dp))

            // Indicador dinâmico de verificação de autenticação
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = LabMintAccent
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Verificando sessão...",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}
