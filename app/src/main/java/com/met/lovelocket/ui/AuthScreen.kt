package com.met.lovelocket.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.met.lovelocket.data.Repo
import com.met.lovelocket.data.friendly
import kotlinx.coroutines.launch

@Composable
fun AuthScreen() {
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var tab by rememberSaveable { mutableStateOf(0) } // 0 sign in, 1 create
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf<String?>(null) }

    val creating = tab == 1
    val valid = email.contains('@') && pass.length >= 6 && (!creating || name.isNotBlank())

    fun submit() {
        if (!valid || busy) return
        focus.clearFocus()
        scope.launch {
            busy = true; error = null; note = null
            try {
                if (creating) {
                    val ready = Repo.signUp(name, email, pass)
                    if (!ready) {
                        note = "Almost there. Open the email we sent and tap the link. It brings you straight back here, signed in."
                    }
                } else {
                    Repo.signIn(email, pass)
                }
            } catch (e: Exception) {
                error = e.friendly()
            }
            busy = false
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 24.dp),
    ) {
        Spacer(Modifier.height(48.dp))
        HeartMark(34.dp)
        Spacer(Modifier.height(20.dp))
        Text(
            buildAnnotatedString {
                append("Little moments,\n")
                withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = Palette.Honey)) { append("just for two.") }
            },
            style = MaterialTheme.typography.displayLarge,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            "Send each other photos that land straight on the Home screen.",
            style = MaterialTheme.typography.bodyLarge,
            color = Palette.Muted,
        )
        Spacer(Modifier.height(36.dp))

        Segmented(
            options = listOf("Sign in", "Create account"),
            selected = tab,
            onSelect = { tab = it; error = null },
        )
        Spacer(Modifier.height(20.dp))

        AnimatedVisibility(
            visible = creating,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column {
                SoftField(name, { name = it.take(40) }, "Your first name")
                Spacer(Modifier.height(12.dp))
            }
        }
        SoftField(email, { email = it.trim() }, "Email", keyboardType = KeyboardType.Email)
        Spacer(Modifier.height(12.dp))
        SoftField(
            pass, { pass = it }, "Password",
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Go,
            password = true,
            onIme = ::submit,
        )
        if (creating) {
            Text(
                "At least 6 characters.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Muted,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
            )
        }
        ErrorLine(error)
        if (note != null) {
            Text(note!!, style = MaterialTheme.typography.bodyMedium, color = Palette.Honey, modifier = Modifier.padding(top = 12.dp))
        }
        Spacer(Modifier.height(24.dp))
        PillButton(
            text = if (creating) "Create account" else "Sign in",
            onClick = ::submit,
            enabled = valid,
            loading = busy,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(40.dp))
    }
}
