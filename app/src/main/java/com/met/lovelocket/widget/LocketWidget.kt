package com.met.lovelocket.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.met.lovelocket.MainActivity
import com.met.lovelocket.R
import com.met.lovelocket.data.SyncWorker
import com.met.lovelocket.data.WidgetKeys
import com.met.lovelocket.data.WidgetStore

private val Ink2 = Color(0xFF241E1B)
private val Cream = Color(0xFFF4ECE1)
private val Muted = Color(0xFFA2958A)
private val Scrim = Color(0x99000000)

class LocketWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent { Content(context) }
    }

    @Composable
    private fun Content(context: Context) {
        val s = currentState<Preferences>()
        val photoId = s[WidgetKeys.ID]
        val from = s[WidgetKeys.FROM]
        val bmp = remember(photoId) { if (photoId != null) WidgetStore.bitmap(context) else null }

        Box(
            GlanceModifier
                .fillMaxSize()
                .cornerRadius(28.dp)
                .background(Ink2)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            if (bmp != null) {
                Image(
                    ImageProvider(bmp),
                    contentDescription = "Latest photo from ${from ?: "your partner"}",
                    contentScale = ContentScale.Crop,
                    modifier = GlanceModifier.fillMaxSize(),
                )
                Column(
                    GlanceModifier.fillMaxSize().padding(10.dp),
                    verticalAlignment = Alignment.Vertical.Bottom,
                    horizontalAlignment = Alignment.Horizontal.Start,
                ) {
                    s[WidgetKeys.CAPTION]?.let { caption ->
                        Box(GlanceModifier.cornerRadius(14.dp).background(Scrim).padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                caption,
                                maxLines = 2,
                                style = TextStyle(color = ColorProvider(Cream), fontSize = 13.sp),
                            )
                        }
                        Spacer(GlanceModifier.height(6.dp))
                    }
                    Box(GlanceModifier.cornerRadius(12.dp).background(Scrim).padding(horizontal = 10.dp, vertical = 4.dp)) {
                        Text(
                            listOfNotNull(from, s[WidgetKeys.AT]?.let { ago(it) }).joinToString("  ·  "),
                            maxLines = 1,
                            style = TextStyle(color = ColorProvider(Cream), fontSize = 12.sp, fontWeight = FontWeight.Medium),
                        )
                    }
                }
            } else {
                Column(
                    GlanceModifier.fillMaxSize().padding(14.dp),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                    horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                ) {
                    Image(
                        ImageProvider(R.drawable.ic_launcher_foreground),
                        contentDescription = null,
                        modifier = GlanceModifier.size(64.dp),
                    )
                    Text(
                        if (from != null) "Waiting for\n$from's first photo" else "Open Love Locket\nto sign in",
                        style = TextStyle(color = ColorProvider(Muted), fontSize = 13.sp, textAlign = TextAlign.Center),
                    )
                }
            }
        }
    }

    private fun ago(at: Long): String {
        val m = (System.currentTimeMillis() - at) / 60_000
        return when {
            m < 1 -> "now"
            m < 60 -> "${m}m"
            m < 60 * 24 -> "${m / 60}h"
            else -> "${m / (60 * 24)}d"
        }
    }
}

class LocketWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LocketWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        SyncWorker.now(context)
    }
}
