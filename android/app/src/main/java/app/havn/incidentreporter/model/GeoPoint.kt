package app.havn.incidentreporter.model

import kotlinx.serialization.Serializable
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

@Serializable
data class LatLng(
    val latitude: Double,
    val longitude: Double
) {
    /** Haversine distance in meters. */
    fun distanceMetersTo(other: LatLng): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(other.latitude - latitude)
        val dLon = Math.toRadians(other.longitude - longitude)
        val lat1 = Math.toRadians(latitude)
        val lat2 = Math.toRadians(other.latitude)
        val a = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        val c = 2 * asin(min(1.0, sqrt(a)))
        return r * c
    }

    /** Destination coordinate moving [distanceMeters] at [bearingDegrees] (0 = North, 90 = East). */
    fun offsetBy(distanceMeters: Double, bearingDegrees: Double): LatLng {
        val r = 6371000.0
        val brng = Math.toRadians(bearingDegrees)
        val lat1 = Math.toRadians(latitude)
        val lon1 = Math.toRadians(longitude)
        val dR = distanceMeters / r
        val lat2 = asin(sin(lat1) * cos(dR) + cos(lat1) * sin(dR) * cos(brng))
        val lon2 = lon1 + atan2(
            sin(brng) * sin(dR) * cos(lat1),
            cos(dR) - sin(lat1) * sin(lat2)
        )
        return LatLng(Math.toDegrees(lat2), Math.toDegrees(lon2))
    }

    /** Bearing in degrees [0, 360) from this point to [other]. */
    fun bearingDegreesTo(other: LatLng): Double {
        val lat1 = Math.toRadians(latitude)
        val lat2 = Math.toRadians(other.latitude)
        val dLon = Math.toRadians(other.longitude - longitude)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    companion object {
        val STOCKHOLM_CENTER = LatLng(59.3326, 18.0649)

        /** Minimum distance in meters from [point] to line segment [a]-[b] using local flat-earth projection. */
        fun distanceToSegmentMeters(point: LatLng, a: LatLng, b: LatLng): Double {
            val cosLat = cos(Math.toRadians(point.latitude))
            val mPerDegLat = 111320.0
            val mPerDegLon = 111320.0 * cosLat

            val px = (point.longitude - a.longitude) * mPerDegLon
            val py = (point.latitude - a.latitude) * mPerDegLat
            val bx = (b.longitude - a.longitude) * mPerDegLon
            val by = (b.latitude - a.latitude) * mPerDegLat

            val lenSq = bx * bx + by * by
            if (lenSq <= 1e-6) return sqrt(px * px + py * py)

            val t = max(0.0, min(1.0, (px * bx + py * by) / lenSq))
            val projX = t * bx
            val projY = t * by
            val dx = px - projX
            val dy = py - projY
            return sqrt(dx * dx + dy * dy)
        }

        /** Minimum distance in meters from [point] to any segment of [polyline]. */
        fun distanceToPolylineMeters(point: LatLng, polyline: List<LatLng>): Double {
            if (polyline.isEmpty()) return Double.MAX_VALUE
            if (polyline.size == 1) return point.distanceMetersTo(polyline.first())
            var best = Double.MAX_VALUE
            for (i in 0 until polyline.lastIndex) {
                val d = distanceToSegmentMeters(point, polyline[i], polyline[i + 1])
                if (d < best) best = d
            }
            return best
        }
    }
}
