package com.met.lovelocket.ui

import android.content.Intent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.met.lovelocket.data.Profile
import com.met.lovelocket.data.Repo
import com.met.lovelocket.data.friendly
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PairScreen(me: Profile, onPaired: () -> Unit) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }

    // If they type my code on their phone, notice it here without a refresh button.
    LaunchedEffect(Unit) {
        while (true) {
            delay(4000)
            if (runCatching { Repo.me() }.getOrNull()?.partnerId != null) onPaired()
        }
    }
    LaunchedEffect(copied) { if (copied) { delay(1800); copied = false } }

    fun pair() {
        if (code.length != 6 || busy) return
        focus.clearFocus()
        scope.launch {
            busy = true; error = null
            try { Repo.link(code); onPaired() } catch (e: Exception) { error = e.friendly() }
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
        Text("Hi ${me.name},", style = MaterialTheme.typography.headlineLarge)
        Text(
            "now find your person.",
            style = MaterialTheme.typography.headlineLarge,
            fontStyle = FontStyle.Italic,
            color = Palette.Honey,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "One of you shares a code, the other types it in. You only do this once.",
            style = MaterialTheme.typography.bodyLarge,
            color = Palette.Muted,
        )

        Spacer(Modifier.height(36.dp))
        Eyebrow("Your code")
        Spacer(Modifier.height(10.dp))
        CodeTiles(
            text = me.pairCode,
            modifier = Modifier
                .semantics { contentDescription = "Your code ${me.pairCode.toCharArray().joinToString(" ")}" }
                .clickable { clipboard.setText(AnnotatedString(me.pairCode)); copied = true },
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(
                if (copied) "Copied" else "Copy",
                { clipboard.setText(AnnotatedString(me.pairCode)); copied = true },
                primary = false,
                modifier = Modifier.weight(1f),
            )
            PillButton(
                "Share",
                {
                    val send = Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, "Pair with me on Chirp! My code is ${me.pairCode}. Get the app here: https://isavictor899.github.io/app2/")
                    ctx.startActivity(Intent.createChooser(send, null))
                },
                primary = false,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(14.dp))
        WaitingLine()

        Spacer(Modifier.height(36.dp))
        Eyebrow("Or type theirs")
        Spacer(Modifier.height(10.dp))
        CodeInput(code, {
            code = it
            error = null
            if (it.length == 6) pair()
        })
        ErrorLine(error)
        Spacer(Modifier.height(20.dp))
        PillButton("Pair up", ::pair, enabled = code.length == 6, loading = busy, modifier = Modifier.fillMaxWidth())

        Spacer(Modifier.height(28.dp))
        TextButton(
            onClick = { scope.launch { Repo.signOut(ctx) } },
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) { Text("Sign out", color = Palette.Muted, style = MaterialTheme.typography.labelMedium) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun CodeTiles(text: String, modifier: Modifier = Modifier, activeIndex: Int = -1) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(6) { i ->
            val ch = text.getOrNull(i)?.toString() ?: ""
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(0.8f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Palette.Ink2)
                    .border(
                        1.dp,
                        if (i == activeIndex) Palette.Honey else Palette.Line,
                        RoundedCornerShape(14.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(ch, fontFamily = Serif, fontSize = 30.sp, color = Palette.Cream)
            }
        }
    }
}

@Composable
private fun CodeInput(value: String, onChange: (String) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    BasicTextField(
        value = value,
        onValueChange = { raw -> onChange(raw.uppercase().filter { it.isLetterOrDigit() }.take(6)) },
        interactionSource = source,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Done,
        ),
        modifier = Modifier.semantics { contentDescription = "Their code" },
        decorationBox = { CodeTiles(value, activeIndex = if (focused) value.length else -1) },
    )
}

@Composable
private fun WaitingLine() {
    val pulse = rememberInfiniteTransition(label = "wait")
    val a by pulse.animateFloat(
        0.25f, 1f,
        infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "dot",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).alpha(a).clip(CircleShape).background(Palette.Honey))
        Spacer(Modifier.width(10.dp))
        Text(
            "This screen moves on by itself once they use your code.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.Muted,
        )
    }
}
