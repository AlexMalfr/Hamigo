package com.malfreyt.alexandre.hamigo

import android.animation.ValueAnimator
import android.graphics.RectF
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.malfreyt.alexandre.hamigo.platform.NativeShare
import com.malfreyt.alexandre.hamigo.platform.WrappedExport
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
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
internal fun WrappedBanner(year: Int, dismiss: (() -> Unit)? = null, open: () -> Unit) {
    val allow = LocalTourNavigationGuard.current
    val feedback = LocalAppFeedback.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(Color(WrappedArtwork.dark)).testTag("wrapped-banner")
        .clickable(role = Role.Button, onClickLabel = "Voir mon année") {
            if (allow()) {
                feedback?.event(FeedbackCue.WRAPPED_OPEN)
                open()
            }
        }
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
        Sleeve(Track.COVER, false, Modifier.fillMaxWidth(if (dismiss == null) .39f else .28f).height(108.dp))
        if (dismiss != null) {
            IconButton(feedbackClick(dismiss), Modifier.align(Alignment.Top).testTag("wrapped-dismiss")) {
                Icon(Icons.Rounded.Close, "Masquer Hamigo Wrapped sur l’accueil pour $year", tint = Cream)
            }
        }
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
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val snapshot by produceState<Wrapped?>(null, progress) {
            val raw = progress.prefs.getString("progress", null)
            value = withContext(Dispatchers.Default) {
                val state = runCatching { JSONObject(raw ?: "{}") }.getOrNull()
                val data = Wrapped.read(state ?: JSONObject(), Instant.now(), ZoneId.systemDefault())
                if (state == null) data.copy(incomplete = true) else data
            }
        }
        snapshot?.let { WrappedPlayer(it, close) } ?: Box(Modifier.fillMaxSize().background(Cream), Alignment.Center) {
            CircularProgressIndicator()
        }
    }
}

@Composable
internal fun WrappedPlayer(data: Wrapped, close: () -> Unit) {
    val context = LocalContext.current
    val export = remember(data) { WrappedExport(data) }
    val stories = export.stories
    val pager = rememberPagerState { stories.size }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    val motion = ValueAnimator.areAnimatorsEnabled()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            visible = true
            try { awaitCancellation() } finally { visible = false }
        }
    }
    val feedback = LocalAppFeedback.current
    // The banner sounds on explicit open. A restored player and a cancelled drag stay silent.
    LaunchedEffect(pager, feedback) {
        var previous = pager.settledPage
        snapshotFlow { pager.settledPage }.collect { index ->
            if (index != previous && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                feedback?.event(when (stories[index].track) {
                    Track.COVER -> FeedbackCue.WRAPPED_OPEN
                    Track.ANSWERS -> FeedbackCue.WRAPPED_TAPE
                    Track.POWER -> FeedbackCue.WRAPPED_DIAL
                    Track.RUN -> FeedbackCue.WRAPPED_PAPER
                    Track.PEAK -> FeedbackCue.WRAPPED_TICKET
                    Track.STYLE -> FeedbackCue.WRAPPED_AWARD
                    Track.FINALE -> FeedbackCue.WRAPPED_OPEN
                })
            }
            previous = index
        }
    }
    fun go(index: Int) {
        if (index !in stories.indices) return
        scope.launch {
            if (motion && abs(index-page)==1) pager.animateScrollToPage(index) else pager.scrollToPage(index)
        }
    }
    var exporting by remember { mutableStateOf(false) }
    var requested by remember { mutableStateOf<IntRange?>(null) }
    fun message(text: String) = Toast.makeText(context,text,Toast.LENGTH_SHORT).show()
    fun exportSlides(indices: IntRange, share: Boolean = false) {
        if (exporting) return
        exporting = true
        scope.launch(Dispatchers.Main.immediate) {
            try {
                if (share) {
                    val file = export.shareFile(context,indices.first)
                    NativeShare.shareFile(context,file,"image/png","Hamigo Wrapped ${data.through.year}")
                } else {
                    val count = export.save(context,indices).size
                    message(if (count==1) "Image enregistrée dans la galerie" else "$count images enregistrées dans la galerie")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("HamigoWrapped", "Export impossible (${e.javaClass.simpleName})")
                message(if (share) "Impossible d’ouvrir le partage." else "Enregistrement impossible. Vérifie l’espace disponible et les autorisations.")
            } finally { exporting = false }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) requested?.let { exportSlides(it) }
        else message("Autorise l’écriture pour enregistrer dans la galerie.")
        requested = null
    }
    fun save(indices: IntRange) {
        if (Build.VERSION.SDK_INT <= 28 && ContextCompat.checkSelfPermission(context,Manifest.permission.WRITE_EXTERNAL_STORAGE)
            != PackageManager.PERMISSION_GRANTED) {
            requested = indices
            permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else exportSlides(indices)
    }

    val view = androidx.compose.ui.platform.LocalView.current
    val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
    val lightPage = WrappedArtwork.background(stories[pager.settledPage].track) != WrappedArtwork.dark
    SideEffect {
        if (window != null) androidx.core.view.WindowCompat.getInsetsController(window,view).apply {
            isAppearanceLightStatusBars = lightPage
            isAppearanceLightNavigationBars = lightPage
        }
    }

    val density = LocalDensity.current
    var controlsHeight by remember { mutableStateOf(76.dp) }
    val dark = Color(WrappedArtwork.dark)
    val paper = Color(WrappedArtwork.paper)
    val current = pager.settledPage
    val enabled = !exporting && !pager.isScrollInProgress
    val navigate by rememberUpdatedState<(Int) -> Unit> { delta ->
        if (!pager.isScrollInProgress) go(pager.settledPage + delta)
    }

    Box(Modifier.fillMaxSize()) {
        // Only the artwork and its edge-to-edge background travel with the gesture.
        HorizontalPager(pager, Modifier.fillMaxSize().testTag("wrapped-player")
            .pointerInput(Unit) {
                detectTapGestures { point ->
                    when {
                        point.x < size.width * .30f -> navigate(-1)
                        point.x > size.width * .70f -> navigate(1)
                    }
                }
            }
            .semantics {
                paneTitle = "Hamigo Wrapped"
                if (current > 0) customActions = listOf(
                    CustomAccessibilityAction("Page précédente") { navigate(-1); true }
                )
            }, key = { stories[it].track }) { i ->
            val story = stories[i]
            val poster = remember(data,i,density.fontScale) { WrappedPoster(data,story,density.fontScale) }
            val accessibility = if (i == page) Modifier.testTag("wrapped-page-$i") else Modifier.clearAndSetSemantics { }
            BoxWithConstraints(accessibility.fillMaxSize().background(Color(poster.background))
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 56.dp, bottom = controlsHeight + if (i == stories.lastIndex) 48.dp else 0.dp),
                contentAlignment = Alignment.Center) {
                val width = maxWidth.coerceAtMost(460.dp)
                val height = width * (poster.layoutHeight / 360f)
                val rotation = if (motion && visible && page == i) rememberInfiniteTransition(label="Pico").animateFloat(
                    0f,1f,infiniteRepeatable(tween(7400,easing=LinearEasing)),label="Illustration") else null
                val reveal = remember { Animatable(if (motion) 0f else 1f) }
                var presented by remember { mutableStateOf(false) }
                LaunchedEffect(current == i, visible, motion) {
                    when {
                        !motion -> reveal.snapTo(1f)
                        current != i -> { presented = false; reveal.snapTo(0f) }
                        presented -> reveal.snapTo(1f)
                        visible -> {
                            presented = true
                            val duration = when (story.track) {
                                Track.STYLE -> 1350
                                Track.POWER, Track.ANSWERS -> 1000
                                else -> 750
                            }
                            reveal.animateTo(1f, tween(duration, easing = LinearEasing))
                        }
                    }
                }
                Box(Modifier.verticalScroll(rememberScrollState())) {
                    Canvas(Modifier.width(width).height(height).semantics { contentDescription=poster.description }) {
                        val c = drawContext.canvas.nativeCanvas
                        val checkpoint = c.save()
                        c.scale(size.width/360f,size.width/360f)
                        if (motion) {
                            val distance = abs(pager.currentPage + pager.currentPageOffsetFraction - i).coerceAtMost(1f)
                            val zoom = 1f - .14f * distance
                            c.scale(zoom, zoom, 180f, poster.layoutHeight / 2f)
                        }
                        poster.draw(c, rotation?.value ?: .17f, reveal.value)
                        c.restoreToCount(checkpoint)
                    }
                }
            }
        }

        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().padding(start=18.dp,end=8.dp,top=8.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Row(Modifier.weight(1f).padding(end=8.dp).testTag("wrapped-progress")
                    .semantics {
                        progressBarRangeInfo = ProgressBarRangeInfo((current+1).toFloat(), 1f..stories.size.toFloat())
                        liveRegion = LiveRegionMode.Polite
                    }, horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                    stories.indices.forEach { index ->
                        // Keep the segment still. Its contrast follows the background passing underneath.
                        val light by remember(pager, index) { derivedStateOf {
                            val x = .05f + .78f * (index + .5f) / stories.size
                            val under = (pager.currentPage + pager.currentPageOffsetFraction + x).toInt()
                                .coerceIn(stories.indices)
                            WrappedArtwork.background(stories[under].track) != WrappedArtwork.dark
                        } }
                        val ink = if (light) dark else paper
                        Box(Modifier.weight(1f).height(5.dp).clip(CircleShape)
                            .background(if (index <= page) ink else ink.copy(alpha=.28f)))
                    }
                }
                IconButton(feedbackClick(close)) {
                    Icon(Icons.Rounded.Close, "Fermer", tint=dark,
                        modifier=Modifier.size(34.dp).background(paper,CircleShape).padding(5.dp))
                }
            }
            Spacer(Modifier.weight(1f))
            if (current == stories.lastIndex) {
                TextButton(feedbackClick { save(stories.indices) },
                    Modifier.align(Alignment.CenterHorizontally).heightIn(min=48.dp).testTag("wrapped-save-all"),
                    enabled=enabled) {
                    Icon(Icons.Rounded.Collections,null,tint=dark)
                    Spacer(Modifier.width(8.dp))
                    Text("Tout enregistrer (${stories.size})",color=dark,fontWeight=FontWeight.Bold)
                }
            }
            Row(Modifier.fillMaxWidth().onSizeChanged { controlsHeight = with(density) { it.height.toDp() } }
                .padding(horizontal=16.dp,vertical=12.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                if (exporting) Box(Modifier.size(48.dp).background(paper,CircleShape),Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(24.dp),color=dark)
                } else IconButton(feedbackClick { save(current..current) },
                    Modifier.background(paper,CircleShape),enabled=enabled) {
                    Icon(Icons.Rounded.FileDownload,"Enregistrer cette image",tint=dark)
                }
                IconButton(feedbackClick { exportSlides(current..current,share=true) },
                    Modifier.background(paper,CircleShape),enabled=enabled) {
                    Icon(Icons.Rounded.Share,"Partager cette image",tint=dark)
                }
                val replay = current == stories.lastIndex
                Button({ if (!pager.isScrollInProgress) go(if(replay) 0 else current+1) },
                    Modifier.weight(1f).heightIn(min=52.dp).testTag("wrapped-next"),
                    contentPadding=PaddingValues(horizontal=8.dp,vertical=10.dp),
                    border=BorderStroke(1.5.dp,paper),
                    colors=ButtonDefaults.buttonColors(containerColor=dark,contentColor=paper)) {
                    val action = when (current) {
                        0 -> "C’est parti"
                        stories.lastIndex -> "Rejouer"
                        stories.lastIndex - 2 -> if (density.fontScale > 1.15f) "Mon style" else "Mon style radio"
                        stories.lastIndex - 1 -> "Mon récap"
                        else -> "Suite"
                    }
                    Text(action, fontWeight=FontWeight.Bold,fontSize=17.sp)
                    if (density.fontScale<=1.4f) Icon(if(replay) Icons.Rounded.Replay else Icons.Rounded.ChevronRight,null)
                }
            }
        }
    }
}
