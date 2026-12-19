package app.havn.incidentreporter.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocalPharmacy
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Tram
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.UUID

enum class SafeHavenCategory(
    val displayName: String,
    val icon: ImageVector,
    val tintColor: Color
) {
    CONVENIENCE_STORE("Convenience Store", Icons.Rounded.Storefront, Color(0xFF0D9488)),
    PHARMACY("Late Pharmacy", Icons.Rounded.LocalPharmacy, Color(0xFF15803D)),
    POLICE_STATION("Police Station", Icons.Rounded.LocalPolice, Color(0xFF1D4ED8)),
    TRANSIT_HUB("Staffed Transit Hub", Icons.Rounded.Tram, Color(0xFF4F46E5)),
    HOSPITAL("Hospital & Emergency", Icons.Rounded.LocalHospital, Color(0xFF059669))
}

data class SafeHaven(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: SafeHavenCategory,
    val coordinate: LatLng,
    val address: String,
    val isOpen24Hours: Boolean = true,
    val note: String = ""
)

object CuratedStockholmHavens {
    val list: List<SafeHaven> = listOf(
        SafeHaven(
            id = "haven-scheele",
            name = "Apoteket C.W. Scheele",
            category = SafeHavenCategory.PHARMACY,
            coordinate = LatLng(59.3338, 18.0558),
            address = "Klarabergsgatan 64, Stockholm",
            isOpen24Hours = true,
            note = "24/7 staffed pharmacy near T-Centralen with security presence."
        ),
        SafeHaven(
            id = "haven-7eleven-vasagatan",
            name = "7-Eleven Vasagatan",
            category = SafeHavenCategory.CONVENIENCE_STORE,
            coordinate = LatLng(59.3316, 18.0574),
            address = "Vasagatan 16, Stockholm",
            isOpen24Hours = true,
            note = "Brightly lit 24-hour store across from Stockholm Central Station."
        ),
        SafeHaven(
            id = "haven-tcentralen-security",
            name = "T-Centralen Metro Security Office",
            category = SafeHavenCategory.TRANSIT_HUB,
            coordinate = LatLng(59.3312, 18.0604),
            address = "Sergels torg / T-Centralen",
            isOpen24Hours = true,
            note = "Staffed SL security and ticket barriers throughout operating hours."
        ),
        SafeHaven(
            id = "haven-norrmalm-police",
            name = "Norrmalm Police Station",
            category = SafeHavenCategory.POLICE_STATION,
            coordinate = LatLng(59.3336, 18.0537),
            address = "Klarabergsviadukten 49, Stockholm",
            isOpen24Hours = true,
            note = "Main central Stockholm police reception and emergency assistance."
        ),
        SafeHaven(
            id = "haven-7eleven-medis",
            name = "7-Eleven Medborgarplatsen",
            category = SafeHavenCategory.CONVENIENCE_STORE,
            coordinate = LatLng(59.3145, 18.0724),
            address = "Götgatan 44, Södermalm",
            isOpen24Hours = true,
            note = "Late-night convenience store directly on Götgatan."
        ),
        SafeHaven(
            id = "haven-sos-emergency",
            name = "Södersjukhuset Emergency",
            category = SafeHavenCategory.HOSPITAL,
            coordinate = LatLng(59.3095, 18.0562),
            address = "Sjukhusbacken 10, Södermalm",
            isOpen24Hours = true,
            note = "24/7 hospital emergency entrance with security personnel."
        ),
        SafeHaven(
            id = "haven-pressbyran-odenplan",
            name = "Pressbyrån Odenplan Metro",
            category = SafeHavenCategory.TRANSIT_HUB,
            coordinate = LatLng(59.3428, 18.0497),
            address = "Odenplan, Vasastan",
            isOpen24Hours = false,
            note = "Staffed transit hub with late hours and commuter train access."
        )
    )
}
