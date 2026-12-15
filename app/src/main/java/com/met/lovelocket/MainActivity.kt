package com.met.lovelocket

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.met.lovelocket.data.Profile
import com.met.lovelocket.data.Repo
import com.met.lovelocket.data.Supa
import com.met.lovelocket.data.SyncWorker
import com.met.lovelocket.data.friendly
import com.met.lovelocket.ui.AuthScreen
import com.met.lovelocket.ui.CameraScreen
import com.met.lovelocket.ui.CenterMessage
import com.met.lovelocket.ui.HeartMark
import com.met.lovelocket.ui.HistoryScreen
import com.met.lovelocket.ui.LoveTheme
import com.met.lovelocket.ui.PairScreen
import com.met.lovelocket.ui.Palette
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.status.SessionStatus

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        Supa.client.handleDeeplinks(intent)
        setContent {
            LoveTheme {
                // Surface sets cream as the default text colour, so text without
                // its own colour never falls back to black on the dark background.
                Surface(Modifier.fillMaxSize(), color = Palette.Ink, contentColor = Palette.Cream) {
                    Box(Modifier.fillMaxSize().systemBarsPadding()) {
                        Root()
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        Supa.client.handleDeeplinks(intent)
    }

    override fun onResume() {
        super.onResume()
        SyncWorker.now(this)
    }
}

private enum class Gate { Loading, SignedOut, SignedIn }

@Composable
private fun Root() {
    val status by Supa.client.auth.sessionStatus.collectAsStateWithLifecycle()
    val gate = when (status) {
        is SessionStatus.Authenticated -> Gate.SignedIn
        is SessionStatus.NotAuthenticated -> Gate.SignedOut
        else -> Gate.Loading
    }
    Crossfade(gate, animationSpec = tween(350), label = "gate") {
        when (it) {
            Gate.Loading -> Splash()
            Gate.SignedOut -> AuthScreen()
            Gate.SignedIn -> SignedIn()
        }
    }
}

@Composable
private fun Splash() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { HeartMark(40.dp) }
}

@Composable
private fun SignedIn() {
    val ctx = LocalContext.current
    var me by remember { mutableStateOf<Profile?>(null) }
    var partner by remember { mutableStateOf<Profile?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(reload) {
        try {
            val p = Repo.me()
                ?: throw IllegalStateException("Your profile is missing. Sign out and create the account again.")
            partner = Repo.partnerOf(p)
            me = p
            error = null
            if (partner != null) SyncWorker.now(ctx)
        } catch (e: Exception) {
            error = e.friendly()
        }
    }

    val m = me
    val pt = partner
    when {
        m == null && error != null ->
            CenterMessage("Couldn't reach Chirp", error ?: "", action = "Try again", onAction = { reload++ })
        m == null -> Splash()
        pt == null -> PairScreen(m, onPaired = { reload++ })
        else -> Together(m, pt)
    }
}

@Composable
private fun Together(me: Profile, partner: Profile) {
    var history by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = history) { history = false }
    AnimatedContent(
        targetState = history,
        transitionSpec = {
            if (targetState) {
                (slideInVertically(tween(320)) { it / 6 } + fadeIn(tween(320))) togetherWith fadeOut(tween(180))
            } else {
                fadeIn(tween(260)) togetherWith (slideOutVertically(tween(260)) { it / 6 } + fadeOut(tween(200)))
            }
        },
        label = "screen",
    ) { showHistory ->
        if (showHistory) {
            HistoryScreen(me, partner, onBack = { history = false })
        } else {
            CameraScreen(me, partner, onHistory = { history = true })
        }
    }
}
