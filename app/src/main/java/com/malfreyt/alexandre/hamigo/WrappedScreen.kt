package com.malfreyt.alexandre.hamigo

import android.animation.ValueAnimator
import android.graphics.RectF
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.*
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

@Composable
internal fun WrappedBanner(year: Int, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(Color(WrappedArtwork.dark)).testTag("wrapped-banner")
        .clickable(onClickLabel = "Voir mon année", onClick = tourNavigation(open))
        .padding(start = 18.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Hamigo Wrapped", color = Cream, fontWeight = FontWeight.Black, fontSize = 20.sp, lineHeight = 23.sp)
            Text("$year", color = Color(WrappedArtwork.yellow), fontWeight = FontWeight.Black, fontSize = 38.sp, lineHeight = 42.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Color(WrappedArtwork.mint), modifier = Modifier.size(20.dp))
                Text("Voir mon année", color = Color(WrappedArtwork.mint), fontWeight = FontWeight.Bold)
            }
        }
        Sleeve(Track.COVER, false, Modifier.fillMaxWidth(.39f).height(108.dp))
    }
}

@Composable
private fun Sleeve(track: Track, animate: Boolean, modifier: Modifier) {
    val rotation = if (animate) rememberInfiniteTransition(label = "Platine").animateFloat(
        0f, 1f, infiniteRepeatable(tween(7400, easing = LinearEasing)), label = "Vinyle") else null
    Canvas(modifier) {
        WrappedArtwork.draw(drawContext.canvas.nativeCanvas, RectF(0f,0f,size.width,size.height), track, rotation?.value ?: .18f)
    }
}

@Composable
internal fun WrappedDialog(progress: Progress, close: () -> Unit) {
    val stories by produceState<List<Story>?>(null) {
        val raw = progress.prefs.getString("progress", null)
        value = withContext(Dispatchers.Default) {
            val state = runCatching { JSONObject(raw ?: "{}") }.getOrNull()
            val data = Wrapped.read(state ?: JSONObject(), Instant.now(), ZoneId.systemDefault())
            (if (state == null) data.copy(incomplete = true) else data).stories()
        }
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        stories?.let { WrappedPlayer(it, close) } ?: Box(Modifier.fillMaxSize().background(Cream), Alignment.Center) {
            CircularProgressIndicator()
        }
    }
}

@Composable
internal fun WrappedPlayer(stories: List<Story>, close: () -> Unit) {
    val pager = rememberPagerState { stories.size }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    val last = page == stories.lastIndex
    val motion = ValueAnimator.areAnimatorsEnabled()
    var playing by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            visible = true
            try { awaitCancellation() } finally { visible = false }
        }
    }
    val elapsed = remember { Animatable(0f) }
    LaunchedEffect(page, playing, visible, pager.isScrollInProgress) {
        elapsed.snapTo(0f)
        if (last) playing = false
        if (motion && playing && visible && !last && !pager.isScrollInProgress) {
            elapsed.animateTo(1f, tween(9500, easing = LinearEasing))
            scope.launch { pager.animateScrollToPage(page+1) }
        }
    }
    fun go(index: Int) {
        if (index !in stories.indices) return
        scope.launch {
            if (motion && abs(index-page)==1) pager.animateScrollToPage(index) else pager.scrollToPage(index)
        }
    }
    val track = stories[page].track
    val bg = Color(WrappedArtwork.background(track))
    val fg = if (track == Track.COVER || track == Track.PEAK) Cream else Ink
    val view = androidx.compose.ui.platform.LocalView.current
    val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
    SideEffect {
        if (window != null) androidx.core.view.WindowCompat.getInsetsController(window,view).apply {
            isAppearanceLightStatusBars = fg == Ink
            isAppearanceLightNavigationBars = fg == Ink
        }
    }
    Column(Modifier.fillMaxSize().background(bg).windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 18.dp, vertical = 10.dp).testTag("wrapped-player")
        .semantics { paneTitle = "Hamigo Wrapped" }) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            stories.indices.forEach { index ->
                Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(fg.copy(alpha=.23f))) {
                    if (index <= page) Box(Modifier.fillMaxHeight().fillMaxWidth(
                        if (page == index && playing) elapsed.value else 1f).background(fg))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${page+1} / ${stories.size}", color=fg, fontWeight=FontWeight.Bold,
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
            if (motion && !last) IconButton(feedbackClick { playing = !playing }) {
                Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    if (playing) "Pause" else "Lecture automatique", tint=fg)
            }
            if (!last) TextButton(feedbackClick { go(stories.lastIndex) }) { Text("Passer", color=fg, fontWeight=FontWeight.Bold) }
            IconButton(feedbackClick(close)) { Icon(Icons.Rounded.Close, "Fermer", tint=fg) }
        }
        HorizontalPager(pager, Modifier.fillMaxWidth().weight(1f), key = { stories[it].track }) { i ->
            val story = stories[i]
            val front = if (story.track == Track.COVER || story.track == Track.PEAK) Cream else Ink
            BoxWithConstraints(Modifier.fillMaxSize().background(Color(WrappedArtwork.background(story.track)))) {
                val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
                val fraction = if (scale > 1.15f && story.note != null) .36f else .45f
                val art = (maxHeight * fraction).coerceIn(112.dp,320.dp)
                val scroll = rememberScrollState()
                LaunchedEffect(scroll.isScrollInProgress) { if (scroll.isScrollInProgress) playing = false }
                Column(Modifier.fillMaxWidth().verticalScroll(scroll).heightIn(min = maxHeight)
                    .padding(vertical = 10.dp, horizontal = 6.dp),
                    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(story.label, fontWeight=FontWeight.ExtraBold, fontSize=23.sp, lineHeight=27.sp,
                        color=front, textAlign=TextAlign.Center, modifier=Modifier.semantics { heading() })
                    val size = when {
                        story.headline.length <= 4 -> 94
                        story.headline.length <= 7 -> 64
                        story.headline.length <= 12 -> 44
                        else -> 38
                    } * (this@BoxWithConstraints.maxWidth.value/370f).coerceIn(.68f,1.1f) / kotlin.math.sqrt(scale)
                    Text(story.headline, color=if(story.track==Track.COVER) Color(WrappedArtwork.yellow) else front,
                        fontSize=size.sp, lineHeight=(size*1.03f).sp, letterSpacing=(-size*.025f).sp,
                        fontWeight=FontWeight.Black, textAlign=TextAlign.Center)
                    Sleeve(story.track, motion && visible && page==i,
                        Modifier.fillMaxWidth().height(art).padding(vertical=6.dp))
                    Text(story.caption, color=front, textAlign=TextAlign.Center, fontSize=19.sp, lineHeight=25.sp,
                        fontWeight=FontWeight.Medium, modifier=Modifier.padding(horizontal=8.dp, vertical=10.dp))
                    story.note?.let {
                        Text(it, color=front, textAlign=TextAlign.Center, fontSize=14.sp, lineHeight=18.sp)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical=6.dp), verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            if (page > 0) OutlinedIconButton(feedbackClick { go(page-1) }, Modifier.size(52.dp),
                border=BorderStroke(2.dp,fg)) { Icon(Icons.Rounded.ChevronLeft, "Précédent", tint=fg) }
            Button(feedbackClick { go(if(last) 0 else page+1) },
                Modifier.weight(1f).heightIn(min=54.dp).testTag("wrapped-next"),
                colors=ButtonDefaults.buttonColors(containerColor=fg, contentColor=bg)) {
                Text(if(last) "Rejouer" else if(page==0) "C’est parti" else "Suite", fontWeight=FontWeight.Bold, fontSize=18.sp)
                Spacer(Modifier.width(6.dp))
                Icon(if(last) Icons.Rounded.Replay else Icons.Rounded.ChevronRight,null)
            }
        }
    }
}
