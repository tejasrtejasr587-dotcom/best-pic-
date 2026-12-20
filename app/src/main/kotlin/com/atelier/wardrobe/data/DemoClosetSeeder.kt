package com.atelier.wardrobe.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Demo closet seeder: draws clean transparent-PNG garment silhouettes on Canvas and
 * inserts them as demo garments for the demo user. At least 5 distinct items per major
 * lane across Female, Male and Unisex profiles.
 */
class DemoClosetSeeder(private val context: Context) {

    private fun drawShirt(canvas: Canvas, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val w = canvas.width.toFloat(); val h = canvas.height.toFloat()
        val body = RectF(w * 0.28f, h * 0.16f, w * 0.72f, h * 0.86f)
        canvas.drawRoundRect(body, 24f, 24f, p)
        // sleeves
        canvas.drawRoundRect(RectF(w * 0.10f, h * 0.18f, w * 0.30f, h * 0.44f), 20f, 20f, p)
        canvas.drawRoundRect(RectF(w * 0.70f, h * 0.18f, w * 0.90f, h * 0.44f), 20f, 20f, p)
        // collar
        val collar = Path().apply {
            moveTo(w * 0.40f, h * 0.16f); lineTo(w * 0.50f, h * 0.24f); lineTo(w * 0.60f, h * 0.16f); lineTo(w * 0.50f, h * 0.20f); close()
        }
        canvas.drawPath(collar, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(60, 0, 0, 0) })
    }

    private fun drawPants(canvas: Canvas, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val w = canvas.width.toFloat(); val h = canvas.height.toFloat()
        canvas.drawRoundRect(RectF(w * 0.30f, h * 0.08f, w * 0.70f, h * 0.40f), 24f, 24f, p)
        canvas.drawRoundRect(RectF(w * 0.30f, h * 0.40f, w * 0.49f, h * 0.92f), 20f, 20f, p)
        canvas.drawRoundRect(RectF(w * 0.51f, h * 0.40f, w * 0.70f, h * 0.92f), 20f, 20f, p)
    }

    private fun drawDress(canvas: Canvas, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val w = canvas.width.toFloat(); val h = canvas.height.toFloat()
        val path = Path().apply {
            moveTo(w * 0.36f, h * 0.10f)             // left shoulder
            lineTo(w * 0.64f, h * 0.10f)             // right shoulder
            lineTo(w * 0.60f, h * 0.40f)             // waist right
            lineTo(w * 0.78f, h * 0.92f)             // hem right
            lineTo(w * 0.22f, h * 0.92f)             // hem left
            lineTo(w * 0.40f, h * 0.40f)             // waist left
            close()
        }
        canvas.drawPath(path, p)
        canvas.drawCircle(w * 0.50f, h * 0.06f, w * 0.05f, p) // neckline hint
    }

    private fun drawShoe(canvas: Canvas, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val w = canvas.width.toFloat(); val h = canvas.height.toFloat()
        val path = Path().apply {
            moveTo(w * 0.15f, h * 0.70f)
            cubicTo(w * 0.20f, h * 0.30f, w * 0.45f, h * 0.25f, w * 0.55f, h * 0.40f)
            lineTo(w * 0.88f, h * 0.62f)
            cubicTo(w * 0.92f, h * 0.68f, w * 0.90f, h * 0.80f, w * 0.82f, h * 0.80f)
            lineTo(w * 0.18f, h * 0.80f)
            close()
        }
        canvas.drawPath(path, p)
    }

    private fun drawJewel(canvas: Canvas, color: Int, hoop: Boolean) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; style = if (hoop) Paint.Style.STROKE else Paint.Style.FILL
            strokeWidth = canvas.width * 0.06f
        }
        val w = canvas.width.toFloat(); val h = canvas.height.toFloat()
        canvas.drawCircle(w * 0.5f, h * 0.45f, w * 0.28f, p)
        if (!hoop) canvas.drawCircle(w * 0.5f, h * 0.45f, w * 0.10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(70, 255, 255, 255) })
    }

    private fun drawBag(canvas: Canvas, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val w = canvas.width.toFloat(); val h = canvas.height.toFloat()
        canvas.drawRoundRect(RectF(w * 0.18f, h * 0.42f, w * 0.82f, h * 0.88f), 24f, 24f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = w * 0.05f
        canvas.drawArc(RectF(w * 0.32f, h * 0.10f, w * 0.68f, h * 0.55f), 180f, 180f, false, p)
    }

    private fun drawWatch(canvas: Canvas, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val w = canvas.width.toFloat(); val h = canvas.height.toFloat()
        canvas.drawRoundRect(RectF(w * 0.42f, h * 0.06f, w * 0.58f, h * 0.94f), 18f, 18f, p)
        p.color = Color.WHITE
        canvas.drawCircle(w * 0.5f, h * 0.5f, w * 0.20f, p)
        p.color = color
        p.strokeWidth = w * 0.03f; p.style = Paint.Style.STROKE
        canvas.drawCircle(w * 0.5f, h * 0.5f, w * 0.20f, p)
    }

    private fun renderPng(draw: (Canvas, Int) -> Unit, colorHex: String, size: Int = 512): ByteArray {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.TRANSPARENT)
        draw(canvas, Color.parseColor(colorHex))
        val out = java.io.ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    private fun savePng(fileName: String, bytes: ByteArray): String {
        val dir = File(context.filesDir, "closet").apply { mkdirs() }
        val f = File(dir, fileName)
        FileOutputStream(f).write(bytes)
        return f.absolutePath
    }

    /** Seeds the demo closet for the demo user and returns the count created. */
    suspend fun seedDemoCloset(dao: GarmentDao, ownerEmail: String): Int {
        data class Item(val name: String, val lane: String, val sub: String, val hex: String,
                        val draw: (Canvas, Int) -> Unit, val formality: Int = 50,
                        val occasions: String = "CASUAL", val fabric: String = "COTTON")
        val items = listOf(
            // Female / Unisex lanes
            Item("Midnight Sheath", "full_dress", "Dresses", "#16161C", ::drawDress, 70, "WORK,FORMAL"),
            Item("Terracotta Saree", "full_dress", "Sarees", "#C0603A", ::drawDress, 85, "FORMAL,PARTY", "SILK"),
            Item("Ivory Kurti", "full_dress", "Kurtis", "#F1E9DC", ::drawDress, 55, "CASUAL,WORK", "COTTON"),
            Item("Emerald Jumpsuit", "full_dress", "Jumpsuits", "#1FA97A", ::drawDress, 65, "PARTY"),
            Item("Blush Lehenga", "full_dress", "Lehengas", "#E5B4A1", ::drawDress, 90, "FORMAL,PARTY", "SILK"),
            Item("White Shirt", "top", "Shirts", "#FFFFFF", ::drawShirt, 65, "WORK,FORMAL"),
            Item("Black Tee", "top", "T-Shirts", "#1E1E24", ::drawShirt, 25, "CASUAL,SPORT"),
            Item("Sky Blouse", "top", "Blouses", "#A9C4EB", ::drawShirt, 60, "WORK"),
            Item("Olive Overshirt", "top", "Shirts", "#6B7052", ::drawShirt, 45, "CASUAL"),
            Item("Champagne Silk Top", "top", "Blouses", "#E7D3B1", ::drawShirt, 70, "PARTY,FORMAL", "SILK"),
            Item("Indigo Straight Jeans", "bottom", "Jeans", "#2A3550", ::drawPants, 50, "CASUAL", "DENIM"),
            Item("Charcoal Trousers", "bottom", "Trousers", "#3A3A40", ::drawPants, 70, "WORK,FORMAL", "WOOL"),
            Item("Ecru Palazzos", "bottom", "Palazzos", "#EFE7D8", ::drawPants, 45, "CASUAL", "LINEN"),
            Item("Black Midi Skirt", "bottom", "Skirts", "#232329", ::drawPants, 65, "WORK,PARTY"),
            Item("Stone Chinos", "bottom", "Chinos", "#B7AF9F", ::drawPants, 55, "CASUAL,WORK"),
            Item("Camel Coat", "outerwear", "Coats", "#B98A54", ::drawShirt, 80, "WORK,FORMAL", "WOOL"),
            Item("Navy Blazer", "outerwear", "Blazers", "#26324F", ::drawShirt, 80, "WORK,FORMAL", "WOOL"),
            Item("Denim Jacket", "outerwear", "Jackets", "#3E5C7A", ::drawShirt, 40, "CASUAL", "DENIM"),
            Item("Ivory Shawl", "outerwear", "Shawls", "#EDE3D3", ::drawShirt, 70, "FORMAL", "SILK"),
            Item("Forest Parka", "outerwear", "Jackets", "#2E4A3A", ::drawShirt, 35, "CASUAL", "SYNTHETIC"),
            Item("Tan Block Heels", "footwear", "Heels", "#A9714B", ::drawShoe, 70, "WORK,PARTY", "SUEDE"),
            Item("White Sneakers", "footwear", "Sneakers", "#F4F4F6", ::drawShoe, 25, "CASUAL,SPORT", "SYNTHETIC"),
            Item("Gold Juttis", "footwear", "Juttis", "#D4AF37", ::drawShoe, 80, "FORMAL,PARTY", "SILK"),
            Item("Black Ankle Boots", "footwear", "Boots", "#1C1C22", ::drawShoe, 60, "CASUAL,WORK", "SUEDE"),
            Item("Nude Flats", "footwear", "Flats", "#D8B8A6", ::drawShoe, 50, "CASUAL,WORK", "SUEDE"),
            // Male / Unisex lanes
            Item("Oxford Shirt", "top", "Shirts", "#DCE4EF", ::drawShirt, 70, "WORK,FORMAL"),
            Item("Forest Polo", "top", "Polos", "#2F5D46", ::drawShirt, 45, "CASUAL"),
            Item("Charcoal Kurta", "top", "Kurtas", "#4A4A52", ::drawShirt, 75, "FORMAL,PARTY", "SILK"),
            Item("Congo Brown Loafers", "footwear", "Loafers", "#6E4B34", ::drawShoe, 70, "WORK,FORMAL", "SUEDE"),
            Item("Steel Sunglasses", "eyewear", "Sunglasses", "#7A7F87", ::drawWatch, 40, "CASUAL"),
            // Accessories (Unisex)
            Item("Gold Jhumkas", "earrings", "Jhumkas", "#D4AF37", { c, col -> drawJewel(c, col, hoop = false) }, 75, "FORMAL,PARTY", "SILK"),
            Item("Silver Hoops", "earrings", "Hoops", "#C9CDD4", { c, col -> drawJewel(c, col, hoop = true) }, 50, "CASUAL,PARTY"),
            Item("Rose Cuff", "wristwear", "Cuffs", "#B76E79", ::drawWatch, 60, "PARTY"),
            Item("Everyday Watch", "wristwear", "Watches", "#23232B", ::drawWatch, 55, "WORK,CASUAL"),
            Item("Tan Tote", "bag", "Totes", "#9C7B52", ::drawBag, 55, "WORK,CASUAL", "SUEDE"),
            Item("Black Clutch", "bag", "Clutches", "#1A1A20", ::drawBag, 80, "FORMAL,PARTY", "SILK")
        )
        return withContext(Dispatchers.IO) {
            val existingNames = dao.allFor(ownerEmail).map { it.name }.toSet()
            var count = 0
            for (item in items) {
                if (item.name in existingNames) continue
                val bytes = renderPng(item.draw, item.hex)
                val uri = savePng("demo_${item.name.lowercase().replace(' ', '_')}.png", bytes)
                dao.upsert(GarmentEntity(
                    ownerEmail = ownerEmail,
                    name = item.name,
                    slotGroup = item.lane,
                    subCategory = item.sub,
                    imageUri = uri,
                    cutoutUri = uri,
                    primaryHex = item.hex,
                    pattern = "SOLID",
                    fabric = item.fabric,
                    fit = "REGULAR",
                    occasions = item.occasions,
                    weather = "ANY",
                    rainSafe = item.fabric != "SUEDE",
                    formality = item.formality
                ))
                count++
            }
            count
        }
    }
}
