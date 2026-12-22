package com.ilactakip.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Ana ekran düzenleri. id 1..10, varsayılan 4 (çocuğa göre gruplu). */
object Layouts {
    const val DEFAULT = 1
    val all = listOf(
        1 to "Sıradaki kartı + liste",
        2 to "Zaman çizelgesi",
        3 to "Halka geri sayım",
        4 to "Kişiye göre gruplu",
        5 to "Yoğun liste",
        6 to "Koyu kartlar",
        7 to "Gün ajandası",
        8 to "Büyük sayaç",
        9 to "Kart ızgarası",
        10 to "Saat şeridi + detay",
    )
}

private val Teal = Color(0xFF0E7C86)
private val Teal2 = Color(0xFF14A3A8)

fun clockText(ms: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))

/** "1 sa 20 dk" / "35 dk" / "şimdi" */
fun remainText(ms: Long): String {
    val m = ms / 60_000
    if (m <= 0) return "şimdi"
    val h = m / 60
    val mm = m % 60
    return if (h > 0) "$h sa $mm dk" else "$mm dk"
}

private fun sortKey(m: Medicine): Long = when {
    m.pendingSince > 0 -> Long.MIN_VALUE
    m.alarmOn && m.nextAt > 0 -> m.nextAt
    else -> Long.MAX_VALUE
}

private fun byNext(list: List<Medicine>) = list.sortedBy { sortKey(it) }

private fun badgeText(m: Medicine, now: Long): String = when {
    m.pendingSince > 0 -> "Şimdi!"
    m.alarmOn && m.nextAt > 0 -> remainText(m.nextAt - now)
    else -> "Alarm yok"
}

private fun timeText(m: Medicine): String =
    if (m.alarmOn && m.nextAt > 0) clockText(m.nextAt) else "--:--"

private fun whoText(m: Medicine): String =
    (if (m.child.isBlank()) "" else m.child + " · ") + "${m.intervalHours} saatte bir"

// ---------- küçük parçalar ----------

@Composable
private fun MiniAvatar(name: String, size: Dp = 40.dp, dim: Boolean = false) {
    val label = name.ifBlank { "?" }.first().uppercase()
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(colorFor(name.ifBlank { "?" }).copy(alpha = if (dim) 0.45f else 1f)),
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp) }
}

@Composable
private fun Badge(text: String, urgent: Boolean, dark: Boolean = false) {
    val bg = when {
        urgent -> MaterialTheme.colorScheme.tertiaryContainer
        dark -> Color.White.copy(alpha = 0.12f)
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val fg = when {
        urgent -> MaterialTheme.colorScheme.onTertiaryContainer
        dark -> Color.White
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    Surface(shape = RoundedCornerShape(50), color = bg) {
        Text(
            text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun CheckButton(onClick: () -> Unit, size: Dp = 40.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { Text("✓", color = MaterialTheme.colorScheme.onPrimary, fontSize = (size.value * 0.5f).sp, fontWeight = FontWeight.Bold) }
}

/** Standart kompakt satır: avatar, ad/çocuk, saat + kalan, ✓ düğmesi. */
@Composable
private fun CompactRow(m: Medicine, now: Long, onOpen: (Medicine) -> Unit, onGiven: (Medicine) -> Unit) {
    val urgent = m.pendingSince > 0
    Row(
        Modifier.fillMaxWidth().clickable { onOpen(m) }.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MiniAvatar(m.child.ifBlank { m.name })
        Column(Modifier.weight(1f)) {
            Text(m.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                whoText(m), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(timeText(m), fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Badge(badgeText(m, now), urgent)
        }
        CheckButton({ onGiven(m) })
    }
}

@Composable
private fun RowCard(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) { content() }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    )
}

// ---------- ana giriş ----------

fun LazyListScope.medLayout(
    layout: Int,
    list: List<Medicine>,
    now: Long,
    onOpen: (Medicine) -> Unit,
    onGiven: (Medicine) -> Unit,
) {
    if (list.isEmpty()) return
    val sorted = byNext(list)
    when (layout) {
        1 -> {
            item { NextHero(sorted.first(), now, onOpen, onGiven) }
            if (sorted.size > 1) {
                item { SectionLabel("DİĞER İLAÇLAR") }
                item { RowCard { Column { sorted.drop(1).forEach { CompactRow(it, now, onOpen, onGiven) } } } }
            }
        }
        2 -> item { Timeline(sorted, now, onOpen, onGiven) }
        3 -> {
            item { RingHero(sorted.first(), now, onOpen, onGiven) }
            if (sorted.size > 1) {
                item { SectionLabel("DİĞER İLAÇLAR") }
                item { RowCard { Column { sorted.drop(1).forEach { CompactRow(it, now, onOpen, onGiven) } } } }
            }
        }
        4 -> {
            val groups = sorted.groupBy { it.child.ifBlank { "Kişi belirtilmedi" } }
            groups.forEach { (child, meds) ->
                item(key = "g_$child") { ChildGroup(child, meds, now, onOpen, onGiven) }
            }
        }
        5 -> item {
            RowCard {
                Column {
                    sorted.forEach { m -> DenseRow(m, now, onOpen, onGiven) }
                }
            }
        }
        6 -> items(sorted, key = { it.id }) { DarkCard(it, now, onOpen, onGiven) }
        7 -> item { Agenda(sorted, now, onOpen, onGiven) }
        8 -> {
            item { BigCounter(sorted.first(), now, onOpen, onGiven) }
            if (sorted.size > 1) {
                item { SectionLabel("DİĞER İLAÇLAR") }
                item { RowCard { Column { sorted.drop(1).forEach { CompactRow(it, now, onOpen, onGiven) } } } }
            }
        }
        9 -> items(sorted.chunked(2), key = { it.first().id }) { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { m -> Box(Modifier.weight(1f)) { GridCard(m, now, onOpen, onGiven) } }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        10 -> item { ClockStrip(sorted, now, onOpen, onGiven) }
        else -> items(sorted, key = { it.id }) { m -> RowCard { CompactRow(m, now, onOpen, onGiven) } }
    }
}

// ---------- 1: sıradaki kartı ----------

@Composable
private fun NextHero(m: Medicine, now: Long, onOpen: (Medicine) -> Unit, onGiven: (Medicine) -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Teal, Teal2)))
            .clickable { onOpen(m) }.padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (m.alarmOn) "SIRADAKİ HATIRLATMA" else "İLAÇ PLANI", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(timeText(m), color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                Text(
                    badgeText(m, now), color = Color.White.copy(alpha = 0.92f), fontSize = 16.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            Text(m.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(whoText(m), color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = { onGiven(m) },
                shape = RoundedCornerShape(14.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Teal),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) { Text("İlacı verdim ✓", fontWeight = FontWeight.Bold) }
        }
    }
}

// ---------- 2: zaman çizelgesi ----------

@Composable
private fun Timeline(list: List<Medicine>, now: Long, onOpen: (Medicine) -> Unit, onGiven: (Medicine) -> Unit) {
    Column {
        list.forEachIndexed { i, m ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.width(52.dp).padding(top = 14.dp), horizontalAlignment = Alignment.End) {
                    Text(timeText(m), fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                    Text(badgeText(m, now), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(18.dp))
                    Box(Modifier.size(12.dp).clip(CircleShape).background(colorFor(m.child.ifBlank { m.name })))
                    if (i < list.size - 1) {
                        Box(
                            Modifier.width(2.dp).height(70.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                    }
                }
                Box(Modifier.weight(1f).padding(bottom = 8.dp)) {
                    RowCard { CompactTimelineBody(m, onOpen, onGiven) }
                }
            }
        }
    }
}

@Composable
private fun CompactTimelineBody(m: Medicine, onOpen: (Medicine) -> Unit, onGiven: (Medicine) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onOpen(m) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(m.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                whoText(m), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        CheckButton({ onGiven(m) }, 36.dp)
    }
}

// ---------- 3: halka ----------

@Composable
private fun RingHero(m: Medicine, now: Long, onOpen: (Medicine) -> Unit, onGiven: (Medicine) -> Unit) {
    val total = m.intervalHours * 3_600_000f
    val left = if (m.alarmOn && m.nextAt > 0) (m.nextAt - now).coerceAtLeast(0) else 0L
    val progress = if (m.pendingSince > 0) 1f else if (total > 0 && m.alarmOn) (1f - left / total).coerceIn(0f, 1f) else 0f
    val track = MaterialTheme.colorScheme.surfaceVariant
    val arc = MaterialTheme.colorScheme.primary
    RowCard {
        Row(
            Modifier.fillMaxWidth().clickable { onOpen(m) }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(Modifier.size(118.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(118.dp)) {
                    val w = 12.dp.toPx()
                    val s = Size(size.width - w, size.height - w)
                    val o = Offset(w / 2, w / 2)
                    drawArc(track, -90f, 360f, false, o, s, style = Stroke(w, cap = StrokeCap.Round))
                    drawArc(arc, -90f, 360f * progress, false, o, s, style = Stroke(w, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(timeText(m), fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    Text(badgeText(m, now), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("SIRADAKİ", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(m.name, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    whoText(m), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Button(onClick = { onGiven(m) }, shape = RoundedCornerShape(12.dp)) { Text("Verdim ✓") }
            }
        }
    }
}

// ---------- 4: çocuğa göre gruplu ----------

@Composable
private fun ChildGroup(child: String, meds: List<Medicine>, now: Long, onOpen: (Medicine) -> Unit, onGiven: (Medicine) -> Unit) {
    val next = meds.firstOrNull { it.pendingSince > 0 || (it.alarmOn && it.nextAt > 0) }
    RowCard {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniAvatar(child, 36.dp)
                Column(Modifier.weight(1f)) {
                    Text(child, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${meds.size} ilaç" + if (next != null) " · sıradaki ${timeText(next)}" else "",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                    )
                }
                if (next != null) Badge(badgeText(next, now), next.pendingSince > 0)
            }
            meds.forEachIndexed { i, m ->
                if (i > 0) Box(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                )
                GroupRow(m, now, onOpen, onGiven)
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun GroupRow(m: Medicine, now: Long, onOpen: (Medicine) -> Unit, onGiven: (Medicine) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onOpen(m) }.padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(timeText(m), fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.width(48.dp), maxLines = 1)
        Column(Modifier.weight(1f)) {
            Text(m.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${m.intervalHours} saatte bir · " + badgeText(m, now), fontSize = 12.sp, maxLines = 1,
                color = MaterialTheme.colorScheme.onSurfaceVariant, overflow = TextOverflow.Ellipsis
            )
        }
        CheckButton({ onGiven(m) }, 36.dp)
    }
}

// ---------- 5: yoğun liste ----------

@Composable
private fun DenseRow(m: Medicine, now: Long, onOpen: (Medicine) -> Unit, onGiven: (Medicine) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onOpen(m) }.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(timeText(m), fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.width(46.dp), maxLines = 1)
        Text(
            m.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
        )
        Text(
            m.child.ifBlank { "-" }, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.widthIn(max = 70.dp)
        )
        Badge(badgeText(m, now), m.pendingSince > 0)
        CheckButton({ onGiven(m) }, 30.dp)
    }
}

// ---------- 6: koyu kartlar ----------

@Composable
private fun DarkCard(m: Medicine, now: Long, onOpen: (Medicine) -> Unit, onGiven: (Medicine) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xFF16232B))
            .clickable { onOpen(m) }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(timeText(m), color = Color(0xFF5FD0D8), fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(m.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(whoText(m), color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Badge(badgeText(m, now), m.pendingSince > 0, dark = true)
        }
        CheckButton({ onGiven(m) }, 48.dp)
    }
}

// ---------- 7: gün ajandası ----------

private fun periodOf(m: Medicine): Int {
    if (m.pendingSince > 0) return 0
    if (!(m.alarmOn && m.nextAt > 0)) return 5
    val c = Calendar.getInstance()
    c.timeInMillis = m.nextAt
    val h = c.get(Calendar.HOUR_OF_DAY)
    return when {
        h < 12 -> 1
        h < 17 -> 2
        h < 22 -> 3
        else -> 4
    }
}

@Composable
private fun Agenda(list: List<Medicine>, now: Long, onOpen: (Medicine) -> Unit, onGiven: (Medicine) -> Unit) {
    val names = listOf("ŞİMDİ", "SABAH", "ÖĞLEDEN SONRA", "AKŞAM", "GECE", "ALARMSIZ")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        list.groupBy { periodOf(it) }.toSortedMap().forEach { (p, meds) ->
            SectionLabel(names[p])
            RowCard { Column { meds.forEach { CompactRow(it, now, onOpen, onGiven) } } }
        }
    }
}

// ---------- 8: büyük sayaç ----------

@Composable
private fun BigCounter(m: Medicine, now: Long, onOpen: (Medicine) -> Unit, onGiven: (Medicine) -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(listOf(Teal, Color(0xFF0A5C64))))
            .clickable { onOpen(m) }.padding(22.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text("SONRAKİ DOZA", color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(
                if (m.pendingSince > 0) "ŞİMDİ" else if (m.alarmOn && m.nextAt > 0) remainText(m.nextAt - now) else "--",
                color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold, maxLines = 1
            )
            Text("${timeText(m)} · ${m.name}", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(whoText(m), color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { onGiven(m) },
                shape = RoundedCornerShape(14.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Teal),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) { Text("İlacı verdim ✓", fontWeight = FontWeight.Bold) }
        }
    }
}

// ---------- 9: ızgara ----------

@Composable
private fun GridCard(m: Medicine, now: Long, onOpen: (Medicine) -> Unit, onGiven: (Medicine) -> Unit) {
    RowCard {
        Column(
            Modifier.fillMaxWidth().clickable { onOpen(m) }.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MiniAvatar(m.child.ifBlank { m.name }, 30.dp)
                Spacer(Modifier.weight(1f))
                CheckButton({ onGiven(m) }, 32.dp)
            }
            Text(timeText(m), fontWeight = FontWeight.Bold, fontSize = 24.sp, maxLines = 1)
            Text(m.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                m.child.ifBlank { "${m.intervalHours} saatte bir" }, fontSize = 12.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Badge(badgeText(m, now), m.pendingSince > 0)
        }
    }
}

// ---------- 10: saat şeridi ----------

@Composable
private fun ClockStrip(list: List<Medicine>, now: Long, onOpen: (Medicine) -> Unit, onGiven: (Medicine) -> Unit) {
    var selId by remember { mutableStateOf<Int?>(null) }
    val sel = list.firstOrNull { it.id == selId } ?: list.first()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            list.forEach { m ->
                val on = m.id == sel.id
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    modifier = Modifier.clickable { selId = m.id }
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            timeText(m), fontWeight = FontWeight.Bold, fontSize = 16.sp,
                            color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            m.child.ifBlank { m.name }, fontSize = 11.sp, maxLines = 1,
                            color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        RowCard {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniAvatar(sel.child.ifBlank { sel.name }, 44.dp)
                    Column(Modifier.weight(1f)) {
                        Text(sel.name, fontWeight = FontWeight.Bold, fontSize = 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            whoText(sel), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Badge(badgeText(sel, now), sel.pendingSince > 0)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { onGiven(sel) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                        Text("İlacı verdim ✓")
                    }
                    OutlinedButton(onClick = { onOpen(sel) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                        Text("Detay")
                    }
                }
            }
        }
    }
}
