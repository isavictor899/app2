package com.met.lovelocket.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.met.lovelocket.data.Images
import com.met.lovelocket.data.Moment
import com.met.lovelocket.data.Profile
import com.met.lovelocket.data.Repo
import com.met.lovelocket.data.friendly
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun cameraGranted(ctx: Context) =
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

@Composable
fun CameraScreen(me: Profile, partner: Profile, onHistory: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    var hasCam by remember { mutableStateOf(cameraGranted(ctx)) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        hasCam = ok
        askedOnce = true
    }
    LaunchedEffect(Unit) {
        if (!hasCam && !askedOnce) permission.launch(Manifest.permission.CAMERA)
    }

    var front by rememberSaveable { mutableStateOf(false) }
    val capture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
    }

    var shot by remember { mutableStateOf<ByteArray?>(null) }
    var caption by rememberSaveable { mutableStateOf("") }
    var capturing by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var latest by remember { mutableStateOf<Moment?>(null) }
    var refresh by remember { mutableIntStateOf(0) }

    LifecycleResumeEffect(Unit) {
        hasCam = cameraGranted(ctx)
        refresh++
        onPauseOrDispose { }
    }
    LaunchedEffect(refresh) {
        runCatching { Repo.latestReceived()?.let { Repo.moments(listOf(it)).first() } }
            .onSuccess { latest = it }
    }
    LaunchedEffect(sent) {
        if (sent) { delay(1600); sent = false }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            error = null
            try {
                shot = withContext(Dispatchers.Default) { Images.fromUri(ctx, uri) }
            } catch (e: Exception) {
                error = "Couldn't open that photo. Try another one."
            }
        }
    }

    fun discard() { shot = null; caption = ""; error = null }

    fun snap() {
        if (capturing) return
        scope.launch {
            capturing = true; error = null
            try {
                shot = Images.capture(capture, mirror = front)
            } catch (e: Exception) {
                error = "Couldn't take that photo. Try again."
            }
            capturing = false
        }
    }

    fun send() {
        val bytes = shot ?: return
        if (sending) return
        keyboard?.hide()
        scope.launch {
            sending = true; error = null
            try {
                Repo.send(bytes, caption, partner.id)
                discard()
                sent = true
            } catch (e: Exception) {
                error = e.friendly()
            }
            sending = false
        }
    }

    fun allowCamera() {
        val act = ctx as? Activity
        val canAsk = !askedOnce ||
            (act != null && ActivityCompat.shouldShowRequestPermissionRationale(act, Manifest.permission.CAMERA))
        if (canAsk) {
            permission.launch(Manifest.permission.CAMERA)
        } else {
            ctx.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)),
            )
        }
    }

    BackHandler(enabled = shot != null && !sending) { discard() }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            PartnerChip(me, partner) { scope.launch { Repo.signOut(ctx) } }
            Spacer(Modifier.weight(1f))
            RoundIcon(Icons.Rounded.GridView, "Your moments", onHistory, size = 44.dp)
        }

        Spacer(Modifier.height(22.dp))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = Palette.Muted)) { append("for ") }
                append(partner.name)
            },
            style = MaterialTheme.typography.headlineMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(14.dp))

        val preview = remember(shot) { shot?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(44.dp))
                .background(Palette.Ink2),
            contentAlignment = Alignment.Center,
        ) {
            when {
                preview != null -> {
                    Image(preview, "Your photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    CaptionField(
                        caption, { caption = it },
                        onDone = { keyboard?.hide() },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(18.dp),
                    )
                }
                hasCam -> CameraPreview(front, capture, Modifier.fillMaxSize())
                else -> CameraOff(::allowCamera)
            }
            if (capturing) {
                Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.18f)))
            }
            val badge by animateFloatAsState(if (sent) 1f else 0f, tween(260), label = "sent")
            if (badge > 0f) {
                Row(
                    Modifier
                        .graphicsLayer {
                            alpha = badge
                            scaleX = 0.9f + 0.1f * badge
                            scaleY = 0.9f + 0.1f * badge
                        }
                        .clip(CircleShape)
                        .background(Palette.Honey)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Sent to ${partner.name} ♥", style = MaterialTheme.typography.labelLarge, color = Palette.OnHoney)
                }
            }
        }
        ErrorLine(error)

        Spacer(Modifier.weight(1f))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (shot == null) {
                RoundIcon(
                    Icons.Rounded.PhotoLibrary, "Choose from gallery",
                    { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                )
                Shutter(onClick = ::snap, enabled = hasCam && !capturing)
                RoundIcon(Icons.Rounded.Cameraswitch, "Flip camera", { front = !front }, enabled = hasCam)
            } else {
                RoundIcon(Icons.Rounded.Close, "Discard photo", ::discard, enabled = !sending)
                SendButton(partner.name, ::send, loading = sending)
                Spacer(Modifier.size(52.dp))
            }
        }
        Spacer(Modifier.weight(1f))

        LatestStrip(latest, partner, onHistory)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun CameraPreview(front: Boolean, capture: ImageCapture, modifier: Modifier) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = remember {
        PreviewView(ctx).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            // TextureView, so the rounded corners clip the live picture too.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    DisposableEffect(front, owner) {
        val future = ProcessCameraProvider.getInstance(ctx)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            val p = future.get()
            provider = p
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
            val lens = if (front) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
            runCatching {
                p.unbindAll()
                p.bindToLifecycle(owner, CameraSelector.Builder().requireLensFacing(lens).build(), preview, capture)
            }
        }, ContextCompat.getMainExecutor(ctx))
        onDispose { provider?.unbindAll() }
    }
    AndroidView(factory = { view }, modifier = modifier)
}

@Composable
private fun CameraOff(onAllow: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
        Icon(Icons.Rounded.PhotoCamera, null, tint = Palette.Muted, modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(12.dp))
        Text(
            "The camera is off",
            style = MaterialTheme.typography.headlineSmall,
            fontStyle = FontStyle.Italic,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Allow it to take photos here, or pick one from your gallery below.",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        PillButton("Allow camera", onAllow, primary = false, modifier = Modifier.width(180.dp))
    }
}

@Composable
private fun Shutter(onClick: () -> Unit, enabled: Boolean) {
    Box(
        Modifier
            .size(84.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .pressable(onClick, enabled = enabled, label = "Take photo")
            .border(4.dp, Palette.Honey, CircleShape)
            .padding(9.dp)
            .clip(CircleShape)
            .background(Palette.Cream),
    )
}

@Composable
private fun SendButton(name: String, onClick: () -> Unit, loading: Boolean) {
    Box(
        Modifier
            .size(84.dp)
            .pressable(onClick, enabled = !loading, label = "Send to $name")
            .clip(CircleShape)
            .background(Palette.Honey),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(30.dp), color = Palette.OnHoney, strokeWidth = 3.dp)
        } else {
            Icon(
                Icons.AutoMirrored.Rounded.Send, "Send to $name",
                tint = Palette.OnHoney,
                modifier = Modifier.size(32.dp).padding(start = 3.dp),
            )
        }
    }
}

@Composable
private fun CaptionField(value: String, onChange: (String) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    BasicTextField(
        value = value,
        onValueChange = { onChange(it.take(80)) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Palette.Cream, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(Palette.Honey),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier.widthIn(min = 190.dp, max = 300.dp),
        decorationBox = { inner ->
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(Palette.Scrim)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (value.isEmpty()) {
                    Text(
                        "Add a message…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Palette.Cream.copy(alpha = 0.7f),
                    )
                }
                inner()
            }
        },
    )
}

@Composable
private fun PartnerChip(me: Profile, partner: Profile, onSignOut: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .clip(CircleShape)
                .background(Palette.Ink2)
                .border(1.dp, Palette.Line, CircleShape)
                .clickable(onClickLabel = "Account") { open = true }
                .padding(start = 5.dp, end = 16.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(partner.name, 32.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                partner.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 160.dp),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Signed in as ${me.name}", color = Palette.Muted) },
                onClick = {},
                enabled = false,
            )
            DropdownMenuItem(
                text = { Text("Sign out") },
                onClick = { open = false; onSignOut() },
            )
        }
    }
}

@Composable
private fun LatestStrip(latest: Moment?, partner: Profile, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Palette.Ink2)
            .clickable(onClickLabel = "Open your moments", onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Palette.Ink3),
            contentAlignment = Alignment.Center,
        ) {
            if (latest != null) {
                AsyncImage(latest.url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Rounded.FavoriteBorder, null, tint = Palette.Muted, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (latest != null) "From ${partner.name}" else "Nothing from ${partner.name} yet",
                style = MaterialTheme.typography.labelMedium,
                color = Palette.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                latest?.photo?.caption ?: if (latest != null) "A new moment" else "Their photos land here and on your widget",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (latest != null) {
            Text(
                shortTime(latest.photo.createdMillis),
                style = MaterialTheme.typography.labelMedium,
                color = Palette.Muted,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Palette.Muted)
    }
}
