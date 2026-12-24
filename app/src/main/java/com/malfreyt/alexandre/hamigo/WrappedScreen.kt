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
    val snapshot by produceState<Wrapped?>(null) {
        val raw = progress.prefs.getString("progress", null)
        value = withContext(Dispatchers.Default) {
            val state = runCatching { JSONObject(raw ?: "{}") }.getOrNull()
            val data = Wrapped.read(state ?: JSONObject(), Instant.now(), ZoneId.systemDefault())
            if (state == null) data.copy(incomplete = true) else data
        }
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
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
                    Track.FINALE -> FeedbackCue.WRAPPED_AWARD
                })
            }
            previous = index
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
    var exporting by remember { mutableStateOf(false) }
    var requested by remember { mutableStateOf<IntRange?>(null) }
    fun message(text: String) = Toast.makeText(context,text,Toast.LENGTH_SHORT).show()
    fun exportSlides(indices: IntRange, share: Boolean = false) {
        if (exporting) return
        playing = false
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
        playing = false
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

    // The entire page owns its color, system-bar underlay, progress and controls.
    HorizontalPager(pager, Modifier.fillMaxSize().testTag("wrapped-player")
        .semantics { paneTitle = "Hamigo Wrapped" }, key = { stories[it].track }) { i ->
        val story = stories[i]
        val density = LocalDensity.current
        val poster = remember(data,i,density.fontScale) { WrappedPoster(data,story,density.fontScale) }
        val fg = Color(poster.ink)
        val bg = Color(poster.background)
        val finale = i == stories.lastIndex
        val enabled = !exporting && !pager.isScrollInProgress
        val accessibility = if (i == page) Modifier else Modifier.clearAndSetSemantics { }
        Column(accessibility.fillMaxSize().background(bg).windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(vertical=8.dp)) {
            Row(Modifier.fillMaxWidth().padding(start=18.dp,end=18.dp,top=4.dp),
                horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                stories.indices.forEach { index ->
                    Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(fg.copy(alpha=.23f))) {
                        if (index <= i) Box(Modifier.fillMaxHeight().fillMaxWidth(
                            if (index == i && playing && i==page) elapsed.value else 1f).background(fg))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(start=20.dp,end=8.dp), verticalAlignment=Alignment.CenterVertically) {
                Text("${i+1} / ${stories.size}", color=fg, fontWeight=FontWeight.Bold,
                    modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
                if (motion && !finale) IconButton(feedbackClick { playing = !playing },enabled=enabled) {
                    Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (playing) "Pause" else "Lecture automatique", tint=fg)
                }
                if (!finale) TextButton({ go(stories.lastIndex) }) { Text("Passer", color=fg, fontWeight=FontWeight.Bold) }
                IconButton(feedbackClick(close)) { Icon(Icons.Rounded.Close, "Fermer", tint=fg) }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.Center) {
                val width = maxWidth.coerceAtMost(460.dp)
                val height = width * (poster.layoutHeight / 360f)
                val scroll = rememberScrollState()
                LaunchedEffect(scroll.isScrollInProgress) { if (scroll.isScrollInProgress) playing = false }
                val rotation = if (motion && visible && page==i) rememberInfiniteTransition(label="Pico").animateFloat(
                    0f,1f,infiniteRepeatable(tween(7400,easing=LinearEasing)),label="Illustration") else null
                Box(Modifier.verticalScroll(scroll)) {
                    Canvas(Modifier.width(width).height(height).semantics { contentDescription=poster.description }) {
                        val c = drawContext.canvas.nativeCanvas
                        val checkpoint = c.save()
                        c.scale(size.width/360f,size.width/360f)
                        poster.draw(c,rotation?.value ?: .17f)
                        c.restoreToCount(checkpoint)
                    }
                }
            }
            if (finale) TextButton(feedbackClick { save(stories.indices) },
                Modifier.align(Alignment.CenterHorizontally).heightIn(min=48.dp).testTag("wrapped-save-all"),enabled=enabled) {
                Icon(Icons.Rounded.Collections,null,tint=fg)
                Spacer(Modifier.width(8.dp))
                Text("Tout enregistrer (${stories.size})",color=fg,fontWeight=FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=4.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                if (i>0) IconButton({ go(i-1) }) { Icon(Icons.Rounded.ChevronLeft,"Précédent",tint=fg) }
                if (exporting) Box(Modifier.size(48.dp),Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(24.dp),color=fg)
                } else IconButton(feedbackClick { save(i..i) }, enabled=enabled) {
                    Icon(Icons.Rounded.FileDownload,"Enregistrer cette image",tint=fg)
                }
                IconButton(feedbackClick { exportSlides(i..i,share=true) },enabled=enabled) {
                    Icon(Icons.Rounded.Share,"Partager cette image",tint=fg)
                }
                Button({ go(if(finale) 0 else i+1) },
                    Modifier.weight(1f).heightIn(min=52.dp).testTag("wrapped-next"),
                    contentPadding=PaddingValues(horizontal=8.dp,vertical=10.dp),
                    colors=ButtonDefaults.buttonColors(containerColor=fg,contentColor=bg)) {
                    Text(if(finale) "Rejouer" else if(i==0) "C’est parti" else "Suite",fontWeight=FontWeight.Bold,fontSize=17.sp)
                    if (density.fontScale<=1.4f) Icon(if(finale) Icons.Rounded.Replay else Icons.Rounded.ChevronRight,null)
                }
            }
        }
    }
}
