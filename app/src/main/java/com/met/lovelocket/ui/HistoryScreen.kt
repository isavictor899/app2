package com.met.lovelocket.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.met.lovelocket.data.Moment
import com.met.lovelocket.data.Profile
import com.met.lovelocket.data.Repo
import com.met.lovelocket.data.friendly
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(me: Profile, partner: Profile, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<Moment>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var toDelete by remember { mutableStateOf<Moment?>(null) }

    LaunchedEffect(reload) {
        refreshing = true
        try {
            items = Repo.moments(Repo.recent())
            error = null
        } catch (e: Exception) {
            error = e.friendly()
        }
        refreshing = false
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to camera", onBack, size = 44.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text("Moments", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "You & ${partner.name}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = refreshing && items != null,
            onRefresh = { reload++ },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            val list = items
            when {
                list == null && error != null ->
                    CenterMessage("Couldn't load", error ?: "", action = "Try again", onAction = { reload++ })
                list == null -> LoadingCards()
                list.isEmpty() ->
                    CenterMessage(
                        "No moments yet",
                        "Photos you and ${partner.name} send each other will collect here.",
                    )
                else -> {
                    val groups = list.groupBy { dayLabel(it.photo.createdMillis) }
                    LazyColumn(
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(22.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        groups.forEach { (day, moments) ->
                            item(key = "day-$day") { Eyebrow(day, Modifier.padding(top = 6.dp)) }
                            items(moments, key = { it.photo.id }) { m ->
                                val mine = m.photo.senderId == me.id
                                MomentCard(
                                    moment = m,
                                    who = if (mine) "You" else partner.name,
                                    avatarName = if (mine) me.name else partner.name,
                                    mine = mine,
                                    onDelete = { toDelete = m },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { m ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            containerColor = Palette.Ink2,
            title = { Text("Delete this photo?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "It disappears for both of you. This can't be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.Muted,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    toDelete = null
                    scope.launch {
                        runCatching { Repo.delete(m.photo) }
                            .onSuccess { items = items?.filterNot { it.photo.id == m.photo.id } }
                            .onFailure { error = it.friendly() }
                    }
                }) { Text("Delete", color = Palette.Coral) }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text("Keep", color = Palette.Cream) }
            },
        )
    }
}

@Composable
private fun MomentCard(moment: Moment, who: String, avatarName: String, mine: Boolean, onDelete: () -> Unit) {
    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(36.dp))
                .background(Palette.Ink2),
        ) {
            AsyncImage(
                model = moment.url,
                contentDescription = moment.photo.caption ?: "Photo from $who",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            moment.photo.caption?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Palette.Cream,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(18.dp)
                        .widthIn(max = 300.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Palette.Scrim)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(avatarName, 26.dp)
            Spacer(Modifier.width(10.dp))
            Text(who, style = MaterialTheme.typography.titleMedium)
            Text(
                "  ·  " + shortTime(moment.photo.createdMillis),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.Muted,
            )
            Spacer(Modifier.weight(1f))
            if (mine) {
                var open by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { open = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.MoreHoriz, "Photo options", tint = Palette.Muted)
                    }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        DropdownMenuItem(
                            text = { Text("Delete", color = Palette.Coral) },
                            onClick = { open = false; onDelete() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingCards() {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        repeat(2) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(36.dp)).background(Palette.Ink2))
            Box(Modifier.width(140.dp).height(14.dp).clip(CircleShape).background(Palette.Ink2))
        }
    }
}
