package com.atelier.wardrobe.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import com.atelier.wardrobe.ai.AdapterConfig
import com.atelier.wardrobe.ai.CutoutEngineResolver
import com.atelier.wardrobe.ai.CutoutUnavailableException
import com.atelier.wardrobe.ai.MlKitCutoutEngine
import com.atelier.wardrobe.data.GarmentDao
import com.atelier.wardrobe.data.GarmentEntity
import com.atelier.wardrobe.taxonomy.WardrobeTaxonomy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Add / Edit Dress screen: capture or pick a photo -> ML Kit transparent cutout
 * (graceful original fallback) -> cutout/original toggle, rotate 90, scale 80-130%,
 * brightness, contrast -> structured details form -> sticky save bar.
 */
@Composable
fun AddDressScreen(
    ownerEmail: String,
    editing: GarmentEntity?,
    dao: GarmentDao,
    lanes: List<WardrobeTaxonomy.Lane>,
    adapterConfig: AdapterConfig = AdapterConfig(),
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photoPath by remember { mutableStateOf<String?>(editing?.imageUri) }
    var cutoutPath by remember { mutableStateOf<String?>(editing?.cutoutUri) }
    var useCutout by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var pickerError by remember { mutableStateOf<String?>(null) }
    var rotateDeg by remember { mutableFloatStateOf(0f) }
    var scale by remember { mutableFloatStateOf(1f) }        // 0.8..1.3
    var brightness by remember { mutableFloatStateOf(1f) }   // color matrix
    var contrast by remember { mutableFloatStateOf(1f) }

    var showCamera by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            scope.launch {
                pickerError = null
                val copied = copyPickedPhoto(File(context.cacheDir, "capture"), "pick_${System.currentTimeMillis()}.jpg") {
                    context.contentResolver.openInputStream(it)
                }
                if (copied == null) {
                    pickerError = "Could not open that photo. Pick another image."
                } else {
                    photoPath = copied.absolutePath
                    cutoutPath = null
                }
            }
        }
    }

    // Details form state
    var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
    var slot by remember(editing) { mutableStateOf(editing?.slotGroup ?: lanes.first().id) }
    var sub by remember(editing) { mutableStateOf(editing?.subCategory ?: lanes.first().subCategories.first()) }
    var primaryHex by remember(editing) { mutableStateOf(editing?.primaryHex ?: "#3A3A40") }
    var secondaryHex by remember(editing) { mutableStateOf(editing?.secondaryHex ?: "") }
    var metal by remember(editing) { mutableStateOf(editing?.metalFinish ?: "") }
    var pattern by remember(editing) { mutableStateOf(editing?.pattern ?: "SOLID") }
    var fabric by remember(editing) { mutableStateOf(editing?.fabric ?: "COTTON") }
    var fit by remember(editing) { mutableStateOf(editing?.fit ?: "REGULAR") }
    var neckline by remember(editing) { mutableStateOf(editing?.neckline ?: "") }
    var sleeve by remember(editing) { mutableStateOf(editing?.sleeve ?: "") }
    var occasions by remember(editing) { mutableStateOf(editing?.occasions ?: "CASUAL") }
    var weather by remember(editing) { mutableStateOf(editing?.weather ?: "ANY") }
    var rainSafe by remember(editing) { mutableStateOf(editing?.rainSafe ?: true) }
    var formality by remember(editing) { mutableFloatStateOf((editing?.formality ?: 50).toFloat()) }
    var brand by remember(editing) { mutableStateOf(editing?.brand ?: "") }
    var size by remember(editing) { mutableStateOf(editing?.size ?: "") }
    var price by remember(editing) { mutableStateOf(editing?.price?.toString() ?: "") }
    var tags by remember(editing) { mutableStateOf(editing?.tags ?: "") }
    var note by remember(editing) { mutableStateOf(editing?.note ?: "") }
    var laundry by remember(editing) { mutableStateOf(editing?.laundryStatus ?: "CLEAN") }
    var detailsOpen by remember { mutableStateOf(false) }

    val modelsDir = remember { File(context.filesDir, "models") }
    val cutoutEngine = remember(adapterConfig) { CutoutEngineResolver.resolve(adapterConfig, modelsDir) }
    val tier1Engine = remember { MlKitCutoutEngine() }

    fun runCutout(path: String) {
        scope.launch {
            busy = true
            try {
                val bytes = withContext(Dispatchers.IO) { File(path).readBytes() }
                val result = try {
                    cutoutEngine.cutout(bytes)
                } catch (_: CutoutUnavailableException) {
                    tier1Engine.cutout(bytes)
                }
                val outPath = withContext(Dispatchers.IO) {
                    val out = File(context.filesDir, "cutouts/cut_${System.currentTimeMillis()}.png").apply { parentFile?.mkdirs() }
                    FileOutputStream(out).write(result.pngBytes)
                    out.absolutePath
                }
                cutoutPath = outPath
                useCutout = !result.usedFallbackOriginal
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                cutoutPath = null
                useCutout = false
            } finally {
                busy = false
            }
        }
    }

    if (showCamera) {
        CameraCaptureSheet(
            onCaptured = { path -> showCamera = false; photoPath = path; runCutout(path) },
            onDismiss = { showCamera = false }
        )
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text(if (editing == null) "Add a piece" else "Edit piece", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton("Camera", { showCamera = true }, modifier = Modifier.weight(1f))
            PrimaryButton("Photo picker", {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.surfaceVariant)
        }
        pickerError?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.height(16.dp))

        photoPath?.let { path ->
            val bmp = remember(path) { BitmapFactory.decodeFile(path) }
            if (bmp != null) {
                val shown = remember(path, cutoutPath, useCutout, rotateDeg, scale, brightness, contrast) {
                    val src = if (useCutout) BitmapFactory.decodeFile(cutoutPath ?: path) ?: bmp else bmp
                    val m = Matrix().apply { postRotate(rotateDeg); postScale(scale, scale) }
                    val cm = ColorMatrix().apply {
                        setScale(brightness, brightness, brightness, 1f)
                        val c = contrast
                        postConcat(ColorMatrix(floatArrayOf(
                            c, 0f, 0f, 0f, (1f - c) * 128f,
                            0f, c, 0f, 0f, (1f - c) * 128f,
                            0f, 0f, c, 0f, (1f - c) * 128f,
                            0f, 0f, 0f, 1f, 0f
                        )))
                    }
                    val rotated = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
                    rotated.asImageBitmap()
                }
                Surface(shape = RoundedCornerShape(LargeRadius), color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(shown, contentDescription = "Garment preview", modifier = Modifier.height(220.dp), contentScale = ContentScale.Fit)
                        if (busy) Text("Cutting out…", style = MaterialTheme.typography.labelMedium) else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Pill("Cutout", useCutout) { useCutout = true }
                                Pill("Original", !useCutout) { useCutout = false }
                                Pill("Rotate 90°", false) { rotateDeg = (rotateDeg + 90f) % 360f }
                            }
                        }
                        Text("Scale ${((scale * 100)).toInt()}%", style = MaterialTheme.typography.labelMedium)
                        Slider(value = scale, onValueChange = { scale = it }, valueRange = 0.8f..1.3f, enabled = !busy)
                        Text("Brightness", style = MaterialTheme.typography.labelMedium)
                        Slider(value = brightness, onValueChange = { brightness = it }, valueRange = 0.5f..1.5f, enabled = !busy)
                        Text("Contrast", style = MaterialTheme.typography.labelMedium)
                        Slider(value = contrast, onValueChange = { contrast = it }, valueRange = 0.5f..1.5f, enabled = !busy)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // Structured details form
        Surface(shape = RoundedCornerShape(LargeRadius), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                Text("Slot group", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    lanes.take(4).forEach { lane ->
                        Pill(lane.title, slot == lane.id) { slot = lane.id; sub = lane.subCategories.first() }
                    }
                }
                if (lanes.size > 4) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        lanes.drop(4).take(4).forEach { lane ->
                            Pill(lane.title, slot == lane.id) { slot = lane.id; sub = lane.subCategories.first() }
                        }
                    }
                }
                Text("Sub-category: $sub", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (WardrobeTaxonomy.laneFor(slot, WardrobeTaxonomy.ProfileType.UNISEX)?.subCategories ?: emptyList()).take(4).forEach { s ->
                        Pill(s, sub == s) { sub = s }
                    }
                }
                OutlinedTextField(value = primaryHex, onValueChange = { primaryHex = it }, label = { Text("Primary hex (#RRGGBB)") })
                OutlinedTextField(value = secondaryHex, onValueChange = { secondaryHex = it }, label = { Text("Secondary hex (optional)") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("", "GOLD", "SILVER", "ROSE").forEach { m ->
                        Pill(m.ifEmpty { "No metal" }, metal == m) { metal = m }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("SOLID", "STRIPE", "CHECK", "FLORAL", "PRINT", "LOUD").forEach { p ->
                        Pill(p.titlecase(), pattern == p) { pattern = p }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("COTTON", "LINEN", "SILK", "WOOL", "DENIM", "SUEDE", "SYNTHETIC").forEach { f ->
                        Pill(f.titlecase(), fabric == f) { fabric = f }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("SLIM", "REGULAR", "RELAXED").forEach { fi ->
                        Pill(fi.titlecase(), fit == fi) { fit = fi }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("", "CREW", "V", "SCOOP", "COLLAR", "BOAT", "HALTER").forEach { n ->
                        Pill(n.ifEmpty { "Neckline -" }, neckline == n) { neckline = n }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("", "SLEEVELESS", "SHORT", "THREE_QUARTER", "FULL").forEach { s ->
                        Pill(s.ifEmpty { "Sleeve -" }, sleeve == s) { sleeve = s }
                    }
                }
                Text("Occasions", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("WORK", "CASUAL", "FORMAL", "PARTY", "SPORT").forEach { o ->
                        val on = occasions.split(',').contains(o)
                        Pill(o.titlecase(), on) {
                            occasions = (occasions.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toMutableList().let {
                                if (on) it.remove(o) else it.add(o)
                                it.joinToString(",")
                            })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ANY", "HOT", "MILD", "COLD").forEach { w ->
                        Pill(w.titlecase(), weather == w) { weather = w }
                    }
                    Pill("Rain safe" + if (rainSafe) " ✓" else "", rainSafe) { rainSafe = !rainSafe }
                }
                Text("Formality: ${formality.toInt()}", style = MaterialTheme.typography.labelMedium)
                Slider(value = formality, onValueChange = { formality = it }, valueRange = 0f..100f)

                // Collapsible Brand/Size/Price/Tags/Note/Laundry
                Surface(
                    onClick = { detailsOpen = !detailsOpen },
                    shape = RoundedCornerShape(SmallRadius),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (detailsOpen) "▾ Brand, size, care" else "▸ Brand, size, care", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (detailsOpen) {
                    OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Brand") })
                    OutlinedTextField(value = size, onValueChange = { size = it }, label = { Text("Size") })
                    OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Price") })
                    OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("Tags (comma separated)") })
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("Clean", laundry == "CLEAN") { laundry = "CLEAN" }
                        Pill("In laundry", laundry == "LAUNDRY") { laundry = "LAUNDRY" }
                    }
                }
            }
        }
        Spacer(Modifier.height(80.dp))
    }

    // Sticky save bar
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Transparent
    ) {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.weight(1f))
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, tonalElevation = 4.dp) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PrimaryButton("Save & Add Next", {
                        scope.launch {
                            saveGarment(dao, ownerEmail, editing, name, slot, sub, photoPath, cutoutPath,
                                primaryHex, secondaryHex.ifBlank { null }, metal.ifBlank { null }, pattern, fabric, fit,
                                neckline.ifBlank { null }, sleeve.ifBlank { null }, occasions, weather, rainSafe,
                                formality.toInt(), brand.ifBlank { null }, size.ifBlank { null }, price.toDoubleOrNull(),
                                tags, note.ifBlank { null }, laundry
                            )
                            name = ""; photoPath = null; cutoutPath = null
                        }
                    }, modifier = Modifier.weight(1f))
                    PrimaryButton("Done · Scroll Closet", onDone, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
}

internal suspend fun saveGarment(
    dao: GarmentDao, ownerEmail: String, editing: GarmentEntity?,
    name: String, slot: String, sub: String, photoPath: String?, cutoutPath: String?,
    primaryHex: String, secondaryHex: String?, metal: String?, pattern: String, fabric: String, fit: String,
    neckline: String?, sleeve: String?, occasions: String, weather: String, rainSafe: Boolean,
    formality: Int, brand: String?, size: String?, price: Double?, tags: String, note: String?, laundry: String
) {
    if (name.isBlank() || photoPath == null) return
    val entity = GarmentEntity(
        id = editing?.id ?: 0L,
        ownerEmail = ownerEmail,
        name = name,
        slotGroup = slot,
        subCategory = sub,
        imageUri = photoPath,
        cutoutUri = cutoutPath,
        primaryHex = primaryHex,
        secondaryHex = secondaryHex,
        metalFinish = metal,
        pattern = pattern,
        fabric = fabric,
        fit = fit,
        neckline = neckline,
        sleeve = sleeve,
        occasions = occasions,
        weather = weather,
        rainSafe = rainSafe,
        formality = formality,
        brand = brand,
        size = size,
        price = price,
        tags = tags,
        note = note,
        laundryStatus = laundry
    )
    dao.upsert(entity)
}

private fun String.titlecase() = lowercase().replaceFirstChar { it.uppercase() }
