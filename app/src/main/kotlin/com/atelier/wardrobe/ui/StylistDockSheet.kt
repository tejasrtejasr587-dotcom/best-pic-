package com.atelier.wardrobe.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.atelier.wardrobe.data.GarmentEntity
import com.atelier.wardrobe.data.SavedOutfitDao
import com.atelier.wardrobe.data.SavedOutfitEntity
import com.atelier.wardrobe.data.UserProfileDao
import com.atelier.wardrobe.data.UserProfileEntity
import com.atelier.wardrobe.data.WearLogDao
import com.atelier.wardrobe.engine.MatchResult
import com.atelier.wardrobe.engine.StyleContext
import com.atelier.wardrobe.engine.StylistEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Stylist dock sheet: live match pill opens the rationale sheet, Auto-Match glides unlocked
 * lanes to their best piece, Wear Today logs a wear, Save Look persists the outfit, and
 * Share Lookbook renders a 1080x1350 #F5F5F7 PNG shared through FileProvider.
 */
@Composable
fun StylistDockSheet(
    ownerEmail: String,
    currentMatch: MatchResult?,
    engine: StylistEngine,
    profile: UserProfileEntity?,
    wearLogDao: WearLogDao,
    outfitDao: SavedOutfitDao,
    onAutoMatch: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var showRationale by remember { mutableStateOf(false) }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            onClick = { showRationale = true },
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.weight(1f)
        ) {
            Column(Modifier.padding(12.dp)) {
                Text(
                    "Match ${currentMatch?.score ?: "--"}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                )
                Text("Why this look", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        PrimaryButton("Auto-Match", onAutoMatch, modifier = Modifier.weight(1f))
    }

    if (showRationale && currentMatch != null) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { showRationale = false }) {
            Surface(shape = RoundedCornerShape(LargeRadius), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Editorial Rationale", style = MaterialTheme.typography.headlineSmall)
                    Text(currentMatch.rationale, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Color ${currentMatch.breakdown.color} · Occasion ${currentMatch.breakdown.occasion} · " +
                            "Weather ${currentMatch.breakdown.weather} · Accessories ${currentMatch.breakdown.accessories}",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    currentMatch.warnings.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton("Wear Today", {
                            scope.launch {
                                val ts = System.currentTimeMillis()
                                listOfNotNull(
                                    currentMatch.picked["top"], currentMatch.picked["bottom"],
                                    currentMatch.picked["footwear"], currentMatch.picked["outerwear"]
                                ).forEach { wearLogDao.insert(com.atelier.wardrobe.data.WearLogEntity(ownerEmail = ownerEmail, garmentId = it.id, wornAt = ts)) }
                                showRationale = false
                            }
                        }, modifier = Modifier.weight(1f))
                        PrimaryButton("Save Look", {
                            scope.launch {
                                val ids = listOfNotNull(
                                    currentMatch.picked["top"], currentMatch.picked["bottom"],
                                    currentMatch.picked["footwear"], currentMatch.picked["outerwear"]
                                ).joinToString(",") { it.id.toString() }
                                outfitDao.insert(
                                    SavedOutfitEntity(
                                        ownerEmail = ownerEmail, title = "Look ${now()}", garmentIds = ids,
                                        score = currentMatch.score, rationale = currentMatch.rationale
                                    )
                                )
                                showRationale = false
                            }
                        }, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.secondary)
                    }
                    PrimaryButton("Share Lookbook", {
                        scope.launch {
                            val file = withContext(Dispatchers.IO) { renderLookbookPng(context, currentMatch) }
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(send, "Share look"))
                        }
                    }, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.tertiary)
                }
            }
        }
    }
}

private var lookCounter = 0
private fun now(): Long = System.currentTimeMillis() + (lookCounter++)

/** Renders the 1080x1350 #F5F5F7 lookbook PNG with the look title, score and pieces. */
internal fun renderLookbookPng(context: Context, match: MatchResult): java.io.File {
    val w = 1080; val h = 1350
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(Color.parseColor("#F5F5F7"))
    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#16161C"); textSize = 64f }
    val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#8A8A93"); textSize = 40f }
    canvas.drawText("Match ${match.score}", 72f, 180f, ink)
    canvas.drawText("ATELIER — today's look", 72f, 260f, sub)
    var y = 420f
    val piece = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E1E24"); textSize = 48f }
    listOfNotNull("top", "bottom", "footwear", "outerwear").mapNotNull { match.picked[it] }.forEach { g ->
        canvas.drawText(g.name, 72f, y, piece)
        y += 110f
    }
    if (match.warnings.isNotEmpty()) {
        val warn = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E0A23B"); textSize = 36f }
        canvas.drawText(match.warnings.first(), 72f, h - 120f, warn)
    }
    val dir = java.io.File(context.filesDir, "shared").apply { mkdirs() }
    val file = java.io.File(dir, "lookbook_${System.currentTimeMillis()}.png")
    java.io.FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return file
}
