package com.barcelonafc.v2.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barcelonafc.v2.data.BarcelonaFeed
import com.barcelonafc.v2.data.BarcelonaRepository
import com.barcelonafc.v2.data.MatchStateMachine
import com.barcelonafc.v2.data.NewsTickerItem
import com.barcelonafc.v2.data.TransferWindowManager
import com.barcelonafc.v2.data.TransferWindowPhase
import com.barcelonafc.v2.data.TransferWindowState
import com.barcelonafc.v2.data.WidgetPrefs
import com.barcelonafc.v2.widget.BarcelonaWidgetUpdater
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun NewsScreen(
    feed: BarcelonaFeed,
    nowMillis: Long,
    highlightedNewsId: String?,
    onClearHighlight: () -> Unit,
    onFeedReloaded: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = remember(nowMillis / 3000L) { WidgetPrefs.loadWidgetSettings(context) }
    val twState = remember(feed.transferWindows, nowMillis / 1000L, settings.transferWindowDemo) {
        TransferWindowManager.resolve(feed.transferWindows, nowMillis, settings.transferWindowDemo)
    }
    var filter by remember { mutableStateOf("ALL") } // ALL, TRANSFER, TIER1, INJURY, CLUB
    var isSyncing by remember { mutableStateOf(false) }

    val sortedNews = remember(feed.newsTicker, highlightedNewsId, twState.isOpen, settings.tier1OnlyWhenClosed) {
        val base = feed.newsTicker.filter { item ->
            if (!twState.isOpen && settings.tier1OnlyWhenClosed && item.tag.equals("TRANSFER", true)) {
                item.tier == 1 || item.tier == 0
            } else true
        }.sortedWith(
            compareByDescending<NewsTickerItem> { if (!highlightedNewsId.isNullOrBlank() && it.id == highlightedNewsId) 1 else 0 }
                .thenByDescending { if (it.isFreshBreaking(nowMillis)) 1 else 0 }
                .thenByDescending { it.publishedAtMillis }
        )
        base
    }

    val filtered = remember(sortedNews, filter) {
        when (filter) {
            "TRANSFER" -> sortedNews.filter { it.tag.equals("TRANSFER", true) }
            "TIER1" -> sortedNews.filter { it.tier == 1 }
            "INJURY" -> sortedNews.filter { it.tag.equals("INJURY", true) }
            "CLUB" -> sortedNews.filter { it.tier == 0 || it.tag.equals("CLUB", true) }
            else -> sortedNews
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Spacer(Modifier.height(2.dp)) }

        if (settings.showTransferWindow) {
            item {
                TransferWindowBannerCard(
                    state = twState,
                    tier1OnlyWhenClosed = settings.tier1OnlyWhenClosed
                )
            }
        }

        item {
            CardBox {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("News & Transfers", color = BarcaColors.TextPrimary, fontWeight = FontWeight.Black, fontSize = 16.sp)
                        val updatedText = if (feed.newsUpdatedAtUtc.isNotBlank()) {
                            "Updated ${formatNewsTimeIst(MatchStateMachine.parseUtcIso(feed.newsUpdatedAtUtc) ?: 0L, nowMillis)}"
                        } else {
                            "Tracking Tier 1 & FC Barcelona sources"
                        }
                        Text(updatedText, color = BarcaColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                    Button(
                        onClick = {
                            if (isSyncing) return@Button
                            isSyncing = true
                            scope.launch {
                                val res = BarcelonaRepository.refreshFromRemote(context)
                                val liveOk = runCatching { com.barcelonafc.v2.data.LiveMatchClient.refreshAll(context, force = true) }.getOrDefault(false)
                                isSyncing = false
                                if (res.isSuccess || liveOk) {
                                    BarcelonaWidgetUpdater.updateAll(context)
                                    onFeedReloaded()
                                    Toast.makeText(context, "Synced live match, table, news & widgets", Toast.LENGTH_SHORT).show()
                                } else {
                                    val msg = res.exceptionOrNull()?.localizedMessage ?: "No connection"
                                    Toast.makeText(context, "Sync failed: $msg", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BarcaColors.Blue),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(Modifier.size(14.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Sync", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Watchlist: Fabrizio Romano · David Ornstein · Matteo Moretto · Gerard Romero · Fernando Polo · Roger Torelló · Mundo Deportivo · SPORT · FCBarcelona.com",
                    color = BarcaColors.TextMuted,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "ALL" to "All (${sortedNews.size})",
                    "TRANSFER" to "Transfers",
                    "TIER1" to "Tier 1 Only",
                    "INJURY" to "Injuries",
                    "CLUB" to "Club"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = filter == key,
                        onClick = {
                            filter = key
                            if (!highlightedNewsId.isNullOrBlank()) onClearHighlight()
                        },
                        label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (key == "TIER1") BarcaColors.Gold else BarcaColors.BlueBright,
                            selectedLabelColor = if (key == "TIER1") Color(0xFF0F172A) else Color.White,
                            containerColor = BarcaColors.Card,
                            labelColor = BarcaColors.TextMuted
                        )
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                CardBox {
                    Text("No stories match this filter right now.", color = BarcaColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text("Tap Sync above or try switching back to All.", color = BarcaColors.TextMuted, fontSize = 11.5.sp)
                }
            }
        } else {
            items(filtered, key = { it.id.ifBlank { it.url + it.headline } }) { item ->
                val isHighlighted = !highlightedNewsId.isNullOrBlank() && item.id == highlightedNewsId
                NewsStoryCard(
                    item = item,
                    nowMillis = nowMillis,
                    isHighlighted = isHighlighted,
                    onReadSource = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)))
                        }.onFailure {
                            Toast.makeText(context, "Unable to open link", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun NewsStoryCard(
    item: NewsTickerItem,
    nowMillis: Long,
    isHighlighted: Boolean,
    onReadSource: () -> Unit
) {
    val breaking = item.isFreshBreaking(nowMillis)
    val badgeBg = when {
        item.tier == 1 -> Color(0xFFFDE047)
        item.tier == 0 -> BarcaColors.BlueBright
        item.tag.equals("TRANSFER", true) -> Color(0xFF0EA5E9)
        item.tag.equals("INJURY", true) -> Color(0xFFEF4444)
        else -> Color(0xFF334155)
    }
    val badgeFg = if (item.tier == 1) Color(0xFF0F172A) else Color.White

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (isHighlighted) Color(0xFF1A2942) else BarcaColors.Card,
        border = BorderStroke(
            width = if (isHighlighted) 1.5.dp else 1.dp,
            color = if (isHighlighted) BarcaColors.Gold else if (breaking) Color(0x66FDE047) else BarcaColors.Border
        )
    ) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = RoundedCornerShape(6.dp), color = badgeBg) {
                        Text(
                            text = item.badgeLabel,
                            color = badgeFg,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    if (breaking) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF4ADE80)))
                            Text("NEW", color = Color(0xFF4ADE80), fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                        }
                    }
                    Text(
                        item.tag.uppercase(Locale.ENGLISH),
                        color = BarcaColors.TextMuted,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    formatNewsTimeIst(item.publishedAtMillis, nowMillis),
                    color = BarcaColors.TextMuted,
                    fontSize = 10.sp
                )
            }

            Text(
                item.headline,
                color = BarcaColors.TextPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 18.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    listOfNotNull(item.journalist.ifBlank { null }, item.source.ifBlank { null }).distinct().joinToString(" · "),
                    color = BarcaColors.TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = onReadSource,
                    shape = RoundedCornerShape(8.dp),
                    color = BarcaColors.CardElevated,
                    border = BorderStroke(1.dp, BarcaColors.Border)
                ) {
                    Text(
                        "Read Source →",
                        color = BarcaColors.Gold,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TransferWindowBannerCard(
    state: TransferWindowState,
    tier1OnlyWhenClosed: Boolean
) {
    val w = state.window
    val accentColor = when (state.phase) {
        TransferWindowPhase.OPENS_SOON -> Color(0xFFF59E0B)
        TransferWindowPhase.OPEN -> Color(0xFF10B981)
        TransferWindowPhase.ENDING_SOON -> Color(0xFFF87171)
        TransferWindowPhase.HIDDEN -> Color(0xFF94A3B8)
    }
    val bgColor = when (state.phase) {
        TransferWindowPhase.OPENS_SOON -> Color(0xFF281D0A)
        TransferWindowPhase.OPEN -> Color(0xFF0A251D)
        TransferWindowPhase.ENDING_SOON -> Color(0xFF2F0D10)
        TransferWindowPhase.HIDDEN -> BarcaColors.Card
    }
    val badgeText = when (state.phase) {
        TransferWindowPhase.OPENS_SOON -> "OPENS IN ≤100H"
        TransferWindowPhase.OPEN -> "WINDOW OPEN"
        TransferWindowPhase.ENDING_SOON -> "● FINAL 100H"
        TransferWindowPhase.HIDDEN -> "CLOSED"
    }
    val headlineLabel = when (state.phase) {
        TransferWindowPhase.OPENS_SOON -> "${w.name.uppercase(Locale.ENGLISH)} OPENS IN"
        TransferWindowPhase.OPEN -> "TIME REMAINING IN ${w.name.uppercase(Locale.ENGLISH)}"
        TransferWindowPhase.ENDING_SOON -> "TRANSFER WINDOW ENDING IN"
        TransferWindowPhase.HIDDEN -> "NEXT WINDOW: ${w.name.uppercase(Locale.ENGLISH)}"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = if (state.phase == TransferWindowPhase.HIDDEN) 0.35f else 0.75f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = RoundedCornerShape(50), color = BarcaColors.Blue.copy(alpha = 0.55f)) {
                    Text(
                        "${w.leagueLabel.uppercase(Locale.ENGLISH)} · ${w.name.uppercase(Locale.ENGLISH)}",
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
                Surface(shape = RoundedCornerShape(50), color = accentColor.copy(alpha = 0.22f), border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f))) {
                    Text(
                        badgeText,
                        color = accentColor,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            if (state.phase != TransferWindowPhase.HIDDEN) {
                Text(headlineLabel, color = BarcaColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                val timerText = when (state.phase) {
                    TransferWindowPhase.OPEN -> TransferWindowManager.formatDaysOrHours(state.remainingMillis)
                    else -> TransferWindowManager.formatHoursMinutesSeconds(state.remainingMillis)
                }
                Text(
                    timerText,
                    color = if (state.phase == TransferWindowPhase.ENDING_SOON) Color(0xFFFCA5A5) else Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
                LinearProgressIndicator(
                    progress = { state.progress.coerceIn(0.02f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = accentColor,
                    trackColor = Color(0x33FFFFFF)
                )
            } else {
                Text(
                    if (w.opensAtMillis > 0L) "Opens ${TransferWindowManager.formatIst(w.opensAtMillis, w.tbc)}" else "Schedule TBC",
                    color = BarcaColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                if (tier1OnlyWhenClosed) {
                    Text(
                        "Off-window mode: showing Tier 1 journalist transfer rumours only (plus club/injury/match news).",
                        color = BarcaColors.Gold,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp
                    )
                }
            }

            if (state.phase != TransferWindowPhase.HIDDEN) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Opens: ${TransferWindowManager.formatIst(w.opensAtMillis, w.tbc)}", color = BarcaColors.TextMuted, fontSize = 11.sp)
                    Text("Closes: ${TransferWindowManager.formatIst(w.closesAtMillis, w.tbc)}", color = if (state.phase == TransferWindowPhase.ENDING_SOON) Color(0xFFFCA5A5) else BarcaColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    state.nextWindow?.let { nxt ->
                        Text("Next: ${nxt.name} (${TransferWindowManager.formatIst(nxt.opensAtMillis, nxt.tbc)})", color = BarcaColors.TextMuted, fontSize = 10.sp)
                    }
                }
            }
            if (state.isDemo) {
                Text("PREVIEW MODE · Switch back to Auto in Widgets tab", color = BarcaColors.Gold, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun formatNewsTimeIst(millis: Long, nowMillis: Long): String {
    if (millis <= 0L) return "Recent"
    val diffMs = (nowMillis - millis).coerceAtLeast(0L)
    val mins = diffMs / 60_000L
    if (mins < 60) return "${mins.coerceAtLeast(1)}m ago"
    val hrs = mins / 60L
    if (hrs < 24) return "${hrs}h ago"
    val fmt = SimpleDateFormat("dd MMM · h:mm a 'IST'", Locale.ENGLISH).apply {
        timeZone = TimeZone.getTimeZone("Asia/Kolkata")
    }
    return fmt.format(Date(millis))
}
