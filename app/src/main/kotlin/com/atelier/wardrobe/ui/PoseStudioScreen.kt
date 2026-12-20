package com.atelier.wardrobe.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.atelier.wardrobe.studio.AutoShutterPhase
import com.atelier.wardrobe.studio.CoachFrame
import com.atelier.wardrobe.studio.FaceBox
import com.atelier.wardrobe.studio.GenderPresentation
import com.atelier.wardrobe.studio.GridStyle
import com.atelier.wardrobe.studio.Keypoints
import com.atelier.wardrobe.studio.NormalizedPose
import com.atelier.wardrobe.studio.Point2
import com.atelier.wardrobe.studio.PoseCoachEngine
import com.atelier.wardrobe.studio.PoseDetectorEngine
import com.atelier.wardrobe.studio.PoseFrame
import com.atelier.wardrobe.studio.PoseLibrary
import com.atelier.wardrobe.studio.PoseNormalizer
import com.atelier.wardrobe.studio.PoseTemplate
import com.atelier.wardrobe.studio.RawFrame
import com.atelier.wardrobe.studio.SKELETON_CONNECTIONS
import com.atelier.wardrobe.studio.ShotType
import com.atelier.wardrobe.studio.ShootingMode
import com.atelier.wardrobe.studio.StudioGeometry
import com.atelier.wardrobe.studio.StudioSelectors
import com.atelier.wardrobe.studio.Vibe
import com.atelier.wardrobe.studio.YuvSampler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

private data class CapturedShot(val file: File, val frame: CoachFrame?)

@Composable
fun PoseStudioScreen(gender: GenderPresentation, onExit: () -> Unit) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.CAMERA) }
    if (!granted) {
        Box(Modifier.fillMaxSize().background(AtelierColors.Obsidian), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Text("Camera access is needed for Live Pose Studio", color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                PrimaryButton("Allow camera", { launcher.launch(Manifest.permission.CAMERA) })
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onExit) { Text("Back", color = Color.White) }
            }
        }
        return
    }
    PoseStudioContent(gender, onExit)
}

private fun studioFaceBox(frame: PoseFrame): FaceBox? {
    val idx = listOf(Keypoints.NOSE, Keypoints.LEFT_EYE, Keypoints.RIGHT_EYE, Keypoints.LEFT_EAR, Keypoints.RIGHT_EAR)
    var minX = Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    var any = false
    for (i in idx) {
        val lm = frame[i]
        if (lm.visibility < PoseNormalizer.MIN_VISIBILITY) continue
        any = true
        minX = minOf(minX, lm.x); maxX = maxOf(maxX, lm.x)
        minY = minOf(minY, lm.y); maxY = maxOf(maxY, lm.y)
    }
    if (!any) return null
    return FaceBox(
        (minX - 0.03f).coerceIn(0f, 1f), (minY - 0.03f).coerceIn(0f, 1f),
        (maxX + 0.03f).coerceIn(0f, 1f), (maxY + 0.03f).coerceIn(0f, 1f)
    )
}

@Composable
private fun PoseStudioContent(gender: GenderPresentation, onExit: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var genderSel by remember { mutableStateOf(gender) }
    var mode by remember { mutableStateOf(ShootingMode.SOLO_PORTRAIT) }
    var vibe by remember { mutableStateOf(Vibe.CASUAL_NATURAL) }
    var shot by remember { mutableStateOf(ShotType.HALF_BODY) }
    var ghostOn by remember { mutableStateOf(true) }
    var ghostOpacity by remember { mutableStateOf(0.6f) }
    var voiceOn by remember { mutableStateOf(true) }
    var autoOn by remember { mutableStateOf(true) }
    var grid by remember { mutableStateOf(GridStyle.RULE_OF_THIRDS) }
    var lensFacing by remember { mutableStateOf(CameraSelector.LENS_FACING_BACK) }
    var selectedTemplateId by remember { mutableStateOf<String?>(null) }
    var coachFrame by remember { mutableStateOf<CoachFrame?>(null) }
    var livePose by remember { mutableStateOf<NormalizedPose?>(null) }
    var captured by remember { mutableStateOf<CapturedShot?>(null) }
    var capturing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val selectors = StudioSelectors(genderSel, mode, vibe, shot)
    val engine = remember { PoseCoachEngine() }
    val detector = remember { PoseDetectorEngine() }
    val analysisBusy = remember { AtomicBoolean(false) }
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val imageCaptureRef = remember { mutableStateOf<ImageCapture?>(null) }
    val front = lensFacing == CameraSelector.LENS_FACING_FRONT

    val selectorsState = rememberUpdatedState(selectors)
    val autoState = rememberUpdatedState(autoOn)

    val captureNow: () -> Unit = {
        val capture = imageCaptureRef.value
        if (capture != null && !capturing) {
            capturing = true
            val dir = File(context.cacheDir, "capture").apply { mkdirs() }
            val file = File(dir, "studio_${System.currentTimeMillis()}.jpg")
            val snapshot = engine.lastEvaluation()
            val options = ImageCapture.OutputFileOptions.Builder(file).build()
            capture.takePicture(options, ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    capturing = false
                    captured = CapturedShot(file, snapshot)
                }

                override fun onError(exception: ImageCaptureException) {
                    capturing = false
                    message = "Couldn't capture — try again"
                }
            })
        }
    }
    val captureNowState = rememberUpdatedState(captureNow)

    val analyzer = remember {
        ImageAnalysis.Analyzer { proxy ->
            if (!analysisBusy.compareAndSet(false, true)) {
                proxy.close()
                return@Analyzer
            }
            val started = AtomicBoolean(false)
            val job = scope.launch(Dispatchers.Default) {
                started.set(true)
                try {
                    val currentSelectors = selectorsState.value
                    val luma = YuvSampler.lumaPlane(proxy)
                    val rgb = YuvSampler.rgbImage(proxy)
                    val poseFrame = detector.detect(proxy)
                    val raw = RawFrame(
                        pose = poseFrame,
                        luma = luma,
                        face = poseFrame?.let { studioFaceBox(it) },
                        scene = rgb,
                        subject = poseFrame?.let { StudioGeometry.subjectBox(it) },
                        torso = poseFrame?.let { StudioGeometry.torsoBox(it) },
                        head = poseFrame?.let { StudioGeometry.headBox(it) },
                        shotType = currentSelectors.shotType,
                        nowMs = SystemClock.elapsedRealtime()
                    )
                    val result = engine.frame(currentSelectors, raw, autoState.value)
                    val normalized = poseFrame?.let { PoseNormalizer.normalize(it) }
                    withContext(Dispatchers.Main) {
                        livePose = normalized
                        coachFrame = result
                        if (result.autoShutter.triggerCapture) captureNowState.value()
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    // A dropped frame keeps the previous reading; preview keeps running.
                } finally {
                    proxy.close()
                    analysisBusy.set(false)
                }
            }
            // If the scope was cancelled before the coroutine body ran, `finally` never executes.
            job.invokeOnCompletion {
                if (!started.get()) {
                    proxy.close()
                    analysisBusy.set(false)
                }
            }
        }
    }

    DisposableEffect(lensFacing) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val analysisExecutor = Executors.newSingleThreadExecutor()
        val future = ProcessCameraProvider.getInstance(context)
        var bound: ProcessCameraProvider? = null
        val listener = Runnable {
            try {
                val provider = future.get()
                bound = provider
                provider.unbindAll()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                    .build()
                analysis.setAnalyzer(analysisExecutor, analyzer)
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                imageCaptureRef.value = capture
                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.Builder().requireLensFacing(lensFacing).build(),
                    preview, analysis, capture
                )
            } catch (_: Throwable) {
                message = "Camera unavailable on this device"
            }
        }
        future.addListener(listener, mainExecutor)
        onDispose {
            try {
                bound?.unbindAll()
            } catch (_: Throwable) {
            }
            imageCaptureRef.value = null
            analysisExecutor.shutdown()
            engine.reset()
            coachFrame = null
            livePose = null
        }
    }

    DisposableEffect(Unit) {
        onDispose { detector.close() }
    }

    var ttsReady by remember { mutableStateOf(false) }
    val ttsRef = remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var engineRef: TextToSpeech? = null
        val tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                try {
                    engineRef?.setLanguage(Locale.US)
                } catch (_: Throwable) {
                }
                ttsReady = true
            }
        }
        engineRef = tts
        ttsRef.value = tts
        onDispose {
            try {
                tts.stop()
                tts.shutdown()
            } catch (_: Throwable) {
            }
            ttsRef.value = null
            ttsReady = false
        }
    }

    val cueText = (coachFrame?.cues ?: emptyList()).joinToString(". ")
    LaunchedEffect(cueText, voiceOn, ttsReady) {
        if (voiceOn && ttsReady && cueText.isNotEmpty()) {
            ttsRef.value?.speak(cueText, TextToSpeech.QUEUE_FLUSH, null, "atelier_studio_cue")
        }
    }
    val countdownSeconds = coachFrame?.autoShutter?.let {
        if (it.phase == AutoShutterPhase.COUNTDOWN) it.countdownSeconds else 0
    } ?: 0
    LaunchedEffect(countdownSeconds, voiceOn, ttsReady) {
        if (voiceOn && ttsReady && countdownSeconds > 0) {
            ttsRef.value?.speak(countdownSeconds.toString(), TextToSpeech.QUEUE_FLUSH, null, "atelier_studio_count")
        }
    }
    LaunchedEffect(message) {
        if (message != null) {
            delay(2200)
            message = null
        }
    }

    fun saveShot(s: CapturedShot) {
        try {
            val dir = File(context.filesDir, "lookbook").apply { mkdirs() }
            s.file.copyTo(File(dir, s.file.name), overwrite = true)
            captured = null
            message = "Saved to lookbook"
        } catch (_: Throwable) {
            message = "Couldn't save — try again"
        }
    }

    fun shareShot(s: CapturedShot) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", s.file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, "Share studio shot"))
        } catch (_: Throwable) {
            message = "Sharing not available"
        }
    }

    val frame = coachFrame
    val ranked = frame?.ranked ?: PoseLibrary.rank(selectors, null)
    val activeTemplate = selectedTemplateId?.let { PoseLibrary.byId(it) } ?: ranked.firstOrNull()
    val ghostAlignment = when {
        frame == null -> 0f
        selectedTemplateId != null -> frame.alignments[selectedTemplateId] ?: 0f
        else -> frame.poseAlignment
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            drawStudioGrid(grid, size)
            if (ghostOn && activeTemplate != null) {
                drawGhost(activeTemplate, livePose, front, ghostOpacity, ghostAlignment)
            }
            frame?.pose?.let { drawLiveSkeleton(it, front) }
        }

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 14.dp)) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StudioPill("‹ Back", false, onExit)
                Spacer(Modifier.weight(1f))
                ScoreChip(frame)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SubScore("Pose", frame?.poseScore)
                SubScore("Light", frame?.lightingScore)
                SubScore("Scene", frame?.sceneScore)
                SubScore("Frame", frame?.framingScore)
            }
            Spacer(Modifier.weight(1f))

            val cues = frame?.cues ?: emptyList()
            if (cues.isNotEmpty()) {
                Surface(shape = RoundedCornerShape(14.dp), color = Color.Black.copy(alpha = 0.62f), contentColor = Color.White) {
                    Text(
                        cues.joinToString("  ·  "),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ranked.forEach { t ->
                    val hasAlignment = frame?.alignments?.containsKey(t.id) == true
                    val pct = ((frame?.alignments?.get(t.id) ?: 0f) * 100f).roundToInt()
                    TemplateCard(
                        name = t.name,
                        alignmentPct = if (hasAlignment) pct else null,
                        selected = t.id == activeTemplate?.id,
                        onClick = { selectedTemplateId = if (selectedTemplateId == t.id) null else t.id }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            SelectorRow("Gender", GenderPresentation.entries, genderSel, { genderLabel(it) }) { genderSel = it }
            SelectorRow("Mode", ShootingMode.entries, mode, { modeLabel(it) }) { mode = it }
            SelectorRow("Vibe", Vibe.entries, vibe, { vibeLabel(it) }) { vibe = it }
            SelectorRow("Shot", ShotType.entries, shot, { shotLabel(it) }) { shot = it }

            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StudioPill("Ghost", ghostOn) { ghostOn = !ghostOn }
                StudioPill("Voice", voiceOn) { voiceOn = !voiceOn }
                StudioPill("Auto", autoOn) { autoOn = !autoOn }
                StudioPill(gridLabel(grid), true) {
                    val all = GridStyle.entries
                    grid = all[(all.indexOf(grid) + 1) % all.size]
                }
                StudioPill(if (front) "Front cam" else "Rear cam", false) {
                    lensFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) CameraSelector.LENS_FACING_BACK else CameraSelector.LENS_FACING_FRONT
                }
            }
            if (ghostOn) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ghost opacity", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp, modifier = Modifier.width(88.dp))
                    Slider(
                        value = ghostOpacity,
                        onValueChange = { ghostOpacity = it },
                        valueRange = 0.15f..1f,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(72.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.25f))
                            .clickable(enabled = !capturing) { captureNow() }
                            .padding(6.dp)
                    ) {
                        Box(Modifier.fillMaxSize().clip(CircleShape).background(Color.White))
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(statusText(frame, autoOn, autoState.value), color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                }
            }
        }

        val auto = frame?.autoShutter
        if (auto != null && auto.phase == AutoShutterPhase.COUNTDOWN) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    auto.countdownSeconds.toString(),
                    color = AtelierColors.Emerald,
                    fontSize = 128.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        message?.let { msg ->
            Box(Modifier.fillMaxSize().padding(bottom = 140.dp), contentAlignment = Alignment.BottomCenter) {
                Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.8f), contentColor = Color.White) {
                    Text(msg, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), fontSize = 13.sp)
                }
            }
        }

        captured?.let { s ->
            CaptureReview(
                shot = s,
                onRetake = { captured = null },
                onSave = { saveShot(s) },
                onShare = { shareShot(s) }
            )
        }
    }
}

private fun statusText(frame: CoachFrame?, autoOn: Boolean, autoEnabledNow: Boolean): String {
    if (!autoOn || !autoEnabledNow) return "Auto-capture off — tap to shoot"
    val auto = frame?.autoShutter ?: return "Aim for 88+ · auto-capture on"
    return when (auto.phase) {
        AutoShutterPhase.COUNTDOWN -> "Hold still — capturing"
        AutoShutterPhase.HOLDING -> "Hold steady…"
        AutoShutterPhase.IDLE -> if ((frame.totalScore) >= 88 && !frame.stable) "Hold still to lock" else "Aim for 88+ · tap to shoot"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) AtelierColors.FocusBlue else Color.Black.copy(alpha = 0.5f),
        contentColor = Color.White,
        border = if (selected) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun ScoreChip(frame: CoachFrame?) {
    val score = frame?.totalScore
    val color = when {
        score == null -> Color.White
        score >= 85 -> AtelierColors.Emerald
        score >= 65 -> AtelierColors.Amber
        else -> Color(0xFFD64541)
    }
    Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.55f), contentColor = color) {
        Text(
            score?.let { "Score $it" } ?: "Score --",
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SubScore(label: String, value: Int?) {
    Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.45f), contentColor = Color.White.copy(alpha = 0.9f)) {
        Text(
            "$label ${value?.toString() ?: "--"}",
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            fontSize = 11.sp
        )
    }
}

@Composable
private fun <T> SelectorRow(label: String, options: List<T>, selected: T, name: (T) -> String, onSelect: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp, modifier = Modifier.width(44.dp))
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { option ->
                StudioPill(name(option), option == selected) { onSelect(option) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TemplateCard(name: String, alignmentPct: Int?, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) AtelierColors.FocusBlue.copy(alpha = 0.9f) else Color.Black.copy(alpha = 0.5f),
        contentColor = Color.White,
        border = if (selected) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(
                alignmentPct?.let { "$it% match" } ?: "Suggested",
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
private fun CaptureReview(shot: CapturedShot, onRetake: () -> Unit, onSave: () -> Unit, onShare: () -> Unit) {
    val bitmap = remember(shot.file) { BitmapFactory.decodeFile(shot.file.path) }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.94f))) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Captured studio photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            val f = shot.frame
            if (f != null) {
                Spacer(Modifier.height(10.dp))
                Text("Score ${f.totalScore}", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Pose ${f.poseScore} · Light ${f.lightingScore} · Scene ${f.sceneScore} · Frame ${f.framingScore}",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 13.sp
                )
                if (f.cues.isNotEmpty()) {
                    Text(
                        f.cues.joinToString(" · "),
                        color = AtelierColors.Amber,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioPill("Retake", false, onRetake)
                StudioPill("Save to lookbook", true, onSave)
                StudioPill("Share", false, onShare)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private fun genderLabel(g: GenderPresentation): String = when (g) {
    GenderPresentation.MALE -> "Men"
    GenderPresentation.FEMALE -> "Women"
    GenderPresentation.UNISEX -> "Neutral"
}

private fun modeLabel(m: ShootingMode): String = when (m) {
    ShootingMode.SOLO_PORTRAIT -> "Solo"
    ShootingMode.COUPLE -> "Couple"
    ShootingMode.GROUP -> "Group"
    ShootingMode.MIRROR_SELFIE -> "Mirror selfie"
    ShootingMode.STREET_CANDID -> "Street"
    ShootingMode.GYM_FITNESS -> "Gym"
    ShootingMode.OUTFIT_SHOWCASE -> "Outfit"
    ShootingMode.SEATED_CAFE -> "Cafe"
}

private fun vibeLabel(v: Vibe): String = when (v) {
    Vibe.EDITORIAL_CONFIDENT -> "Editorial"
    Vibe.CASUAL_NATURAL -> "Casual"
    Vibe.CINEMATIC_MOODY -> "Cinematic"
    Vibe.MINIMAL_AESTHETIC -> "Minimal"
    Vibe.STREETWEAR_URBAN -> "Streetwear"
    Vibe.TRADITIONAL_ETHNIC -> "Traditional"
    Vibe.PROFESSIONAL_LINKEDIN -> "LinkedIn"
    Vibe.PLAYFUL_DYNAMIC -> "Playful"
}

private fun shotLabel(s: ShotType): String = when (s) {
    ShotType.HEADSHOT -> "Headshot"
    ShotType.HALF_BODY -> "Half body"
    ShotType.THREE_QUARTER -> "3/4"
    ShotType.FULL_BODY -> "Full body"
}

private fun gridLabel(g: GridStyle): String = when (g) {
    GridStyle.OFF -> "Grid off"
    GridStyle.RULE_OF_THIRDS -> "Thirds"
    GridStyle.GOLDEN_RATIO -> "Golden"
    GridStyle.CENTER -> "Center"
}

private fun DrawScope.drawStudioGrid(grid: GridStyle, size: Size) {
    val c = Color.White.copy(alpha = 0.22f)
    val w = 1.dp.toPx()
    when (grid) {
        GridStyle.OFF -> Unit
        GridStyle.RULE_OF_THIRDS, GridStyle.GOLDEN_RATIO -> {
            val lines = if (grid == GridStyle.RULE_OF_THIRDS) listOf(1f / 3f, 2f / 3f) else listOf(0.382f, 0.618f)
            for (f in lines) {
                drawLine(c, Offset(size.width * f, 0f), Offset(size.width * f, size.height), w)
                drawLine(c, Offset(0f, size.height * f), Offset(size.width, size.height * f), w)
            }
        }
        GridStyle.CENTER -> {
            drawLine(c, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), w)
            drawLine(c, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), w)
        }
    }
}

private fun DrawScope.drawGhost(
    template: PoseTemplate,
    live: NormalizedPose?,
    front: Boolean,
    opacity: Float,
    alignment: Float
) {
    val progress = ((alignment - 0.60f) / 0.25f).coerceIn(0f, 1f)
    val ghostColor = lerp(Color.White, AtelierColors.Emerald, progress)
    val ghostAlpha = (opacity * (0.35f + 0.5f * progress)).coerceIn(0.05f, 0.95f)
    val mirror = if (front) -1f else 1f
    val anchorX: Float
    val anchorY: Float
    val scale: Float
    if (live != null) {
        anchorX = (if (front) 1f - live.hipMid.x else live.hipMid.x) * size.width
        anchorY = live.hipMid.y * size.height
        scale = live.torsoLength * size.height
    } else {
        anchorX = size.width * 0.5f
        anchorY = size.height * 0.64f
        scale = size.height * 0.21f
    }
    fun screen(p: Point2) = Offset(anchorX + p.x * scale * mirror, anchorY + p.y * scale)

    val sl = template.landmarks[Keypoints.LEFT_SHOULDER]
    val sr = template.landmarks[Keypoints.RIGHT_SHOULDER]
    val hl = template.landmarks[Keypoints.LEFT_HIP]
    val hr = template.landmarks[Keypoints.RIGHT_HIP]
    if (sl != null && sr != null && hl != null && hr != null) {
        val a = screen(sl); val b = screen(sr); val c = screen(hr); val d = screen(hl)
        val torso = Path().apply {
            moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
        }
        drawPath(torso, ghostColor.copy(alpha = 0.14f * opacity + 0.06f * progress))
    }
    val stroke = 2.4.dp.toPx() + 1.6.dp.toPx() * progress
    for ((a, b) in SKELETON_CONNECTIONS) {
        val pa = template.landmarks[a] ?: continue
        val pb = template.landmarks[b] ?: continue
        drawLine(ghostColor.copy(alpha = ghostAlpha), screen(pa), screen(pb), strokeWidth = stroke, cap = StrokeCap.Round)
    }
    val jointRadius = 2.2.dp.toPx() + 1f * progress
    for (p in template.landmarks.values) {
        drawCircle(ghostColor.copy(alpha = ghostAlpha), radius = jointRadius, center = screen(p))
    }
}

private fun DrawScope.drawLiveSkeleton(pose: PoseFrame, front: Boolean) {
    val c = Color.White.copy(alpha = 0.42f)
    fun screen(i: Int): Offset? {
        val lm = pose[i]
        if (lm.visibility < PoseNormalizer.MIN_VISIBILITY) return null
        val x = (if (front) 1f - lm.x else lm.x) * size.width
        return Offset(x, lm.y * size.height)
    }
    for ((a, b) in SKELETON_CONNECTIONS) {
        val pa = screen(a) ?: continue
        val pb = screen(b) ?: continue
        drawLine(c, pa, pb, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    }
}
