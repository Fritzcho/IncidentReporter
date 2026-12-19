package app.havn.incidentreporter

import app.havn.incidentreporter.data.local.SampleIncidents
import app.havn.incidentreporter.model.IncidentSeverity
import app.havn.incidentreporter.model.LatLng
import app.havn.incidentreporter.model.RouteDanger
import app.havn.incidentreporter.model.TransitDeparture
import app.havn.incidentreporter.model.TransitMode
import app.havn.incidentreporter.model.TransitSafetyAlert
import app.havn.incidentreporter.model.TransitServiceStatus
import app.havn.incidentreporter.service.SafetyTimerService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyDomainTests {

    @Test
    fun haversineDistance_centralStockholm_isReasonable() {
        val tCentralen = LatLng(59.3310, 18.0604)
        val slussen = LatLng(59.3195, 18.0722)
        val dist = tCentralen.distanceMetersTo(slussen)
        assertTrue("Expected ~1.4km, got $dist", dist in 1200.0..1700.0)
    }

    @Test
    fun routeDanger_penaltyDecaysWithAge() {
        val now = 1_700_000_000_000L
        val recent = RouteDanger("1", "Recent", LatLng.STOCKHOLM_CENTER, IncidentSeverity.HIGH, now - 3_600_000L)
        val older = RouteDanger("2", "Older", LatLng.STOCKHOLM_CENTER, IncidentSeverity.HIGH, now - 10 * 3_600_000L)
        val expired = RouteDanger("3", "Expired", LatLng.STOCKHOLM_CENTER, IncidentSeverity.HIGH, now - 30 * 3_600_000L)

        assertEquals(1200.0, recent.penaltySeconds(now), 0.1)
        assertEquals(720.0, older.penaltySeconds(now), 0.1)
        assertEquals(0.0, expired.penaltySeconds(now), 0.1)
    }

    @Test
    fun transitSafetyAlert_swedishSeverityClassification() {
        assertEquals(IncidentSeverity.HIGH, TransitSafetyAlert.severityForMessage("Polisinsats vid T-Centralen"))
        assertEquals(IncidentSeverity.MEDIUM, TransitSafetyAlert.severityForMessage("Obehörig person i spår vid Slussen"))
        assertEquals(IncidentSeverity.LOW, TransitSafetyAlert.severityForMessage("Skadegörelse på perrongen"))
        assertNull(TransitSafetyAlert.severityForMessage("Hissen är ur funktion på norra uppgången"))
    }

    @Test
    fun transitServiceStatus_detectsRunningAndClosed() {
        val now = 1_700_000_000_000L
        val soon = TransitDeparture("1", TransitMode.METRO, "17", "Åkeshov", now + 300_000L, now + 300_000L)
        val later = TransitDeparture("2", TransitMode.METRO, "17", "Åkeshov", now + 7_200_000L, now + 7_200_000L)

        val running = TransitServiceStatus.evaluate(listOf(soon, later), now)
        assertTrue(running is TransitServiceStatus.Running)
        assertNotNull((running as TransitServiceStatus.Running).lastDeparture)

        val closed = TransitServiceStatus.evaluate(listOf(later), now)
        assertTrue(closed is TransitServiceStatus.Closed)
    }

    @Test
    fun shareCodeFormat_matchesHavnPattern() {
        val code = SafetyTimerService.generateShareCode()
        assertTrue(code.matches(Regex("^HAVN-[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{4}$")))
    }

    @Test
    fun sampleIncidents_seeds14StockholmRecords() {
        val samples = SampleIncidents.create()
        assertEquals(14, samples.size)
        assertTrue(samples.all { it.latitude in 59.0..60.0 && it.longitude in 17.5..18.5 })
    }
}
