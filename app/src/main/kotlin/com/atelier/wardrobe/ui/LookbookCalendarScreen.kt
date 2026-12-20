package com.atelier.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.atelier.wardrobe.data.GarmentEntity
import com.atelier.wardrobe.data.SavedOutfitEntity
import com.atelier.wardrobe.data.UserProfileEntity
import com.atelier.wardrobe.data.WearLogEntity
import com.atelier.wardrobe.engine.StylistEngine
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Lookbook: saved looks, monthly wear calendar, laundry toggle, cost-per-wear,
 * wardrobe gaps and the smart trip capsule packer.
 */
@Composable
fun LookbookCalendarScreen(
    ownerEmail: String,
    garments: List<GarmentEntity>,
    savedLooks: List<SavedOutfitEntity>,
    wearLog: List<WearLogEntity>,
    profile: UserProfileEntity?,
    garmentDao: com.atelier.wardrobe.data.GarmentDao,
    onOpenEdit: (GarmentEntity) -> Unit
) {
    val scope = rememberCoroutineScope()
    val engine = remember { StylistEngine() }
    val gaps = remember(garments) { engine.analyzeGaps(garments) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text("Lookbook", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(14.dp))
        Text("Cost per wear", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        val wearCounts = wearLog.groupingBy { it.garmentId }.eachCount()
        val cpw = garments.mapNotNull { g ->
            g.price?.let { price ->
                val wears = (wearCounts[g.id] ?: 0)
                if (wears > 0) Triple(g.name, price / wears, wears) else null
            }
        }.sortedBy { it.second }.take(5)
        if (cpw.isEmpty()) {
            Text("Wear pieces to see cost-per-wear here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            cpw.forEach { (name, per, wears) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "%.0f wears · ₹%.0f/wear".format(wears, per),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("This month", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        val cal = Calendar.getInstance()
        val monthWears = wearLog.filter {
            val c = Calendar.getInstance().apply { timeInMillis = it.wornAt }
            c.get(Calendar.MONTH) == cal.get(Calendar.MONTH) && c.get(Calendar.YEAR) == cal.get(Calendar.YEAR)
        }
        val daysWithWears = monthWears.map { wear ->
            Calendar.getInstance().apply { timeInMillis = wear.wornAt }.get(Calendar.DAY_OF_MONTH)
        }.distinct().sorted()
        Text(
            if (daysWithWears.isEmpty()) "No wears logged this month yet."
            else "Days worn: ${daysWithWears.joinToString(", ")}",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(18.dp))
        Text("Laundry", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        val inLaundry = garments.filter { it.laundryStatus == "LAUNDRY" }
        if (inLaundry.isEmpty()) Text("Everything is clean.", style = MaterialTheme.typography.bodyMedium)
        else inLaundry.forEach { g ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(g.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Pill("Mark clean", false) {
                    scope.launch { garmentDao.setLaundry(g.id, "CLEAN") }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("Wardrobe gaps", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        if (gaps.isEmpty()) Text("No gaps — your wardrobe covers the essentials.", style = MaterialTheme.typography.bodyMedium)
        else gaps.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Spacer(Modifier.height(18.dp))
        Text("Trip capsule packer", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        var days by remember { mutableIntStateOf(4) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(2, 4, 7).forEach { d -> Pill("$d days", days == d) { days = d } }
        }
        val capsule = remember(garments, days) {
            engine.packCapsule(garments, days, "CASUAL", "MILD")
        }
        if (capsule.isEmpty()) Text("Add pieces first.", style = MaterialTheme.typography.bodyMedium)
        else Text("${capsule.size} pieces: " + capsule.joinToString(", ") { it.name }, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(18.dp))
        Text("Saved looks", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        if (savedLooks.isEmpty()) Text("No saved looks yet — save one from the stylist dock.", style = MaterialTheme.typography.bodyMedium)
        else savedLooks.forEach { look ->
            Surface(shape = RoundedCornerShape(SmallRadius), color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Text("${look.title} · Match ${look.score}", style = MaterialTheme.typography.titleMedium)
                    Text(look.rationale, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
