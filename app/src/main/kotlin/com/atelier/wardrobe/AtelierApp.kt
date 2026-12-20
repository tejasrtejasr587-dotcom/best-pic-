package com.atelier.wardrobe

import android.app.Application
import com.atelier.wardrobe.data.AtelierDatabase

class AtelierApp : Application() {
    val database: AtelierDatabase by lazy { AtelierDatabase.get(this) }
}
