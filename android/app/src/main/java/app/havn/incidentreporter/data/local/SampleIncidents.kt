package app.havn.incidentreporter.data.local

import app.havn.incidentreporter.model.Incident
import app.havn.incidentreporter.model.IncidentCategory
import app.havn.incidentreporter.model.IncidentSeverity

/**
 * 14 Central Stockholm sample incidents mirroring the iOS pre-seed dataset.
 */
object SampleIncidents {
    fun create(nowMs: Long = System.currentTimeMillis()): List<Incident> {
        fun hoursAgo(h: Double) = nowMs - (h * 3_600_000.0).toLong()

        return listOf(
            Incident(
                id = "sample-stockholm-1",
                externalId = "sample-stockholm-1",
                title = "Aggressive shouting near T-Centralen exit",
                details = "Group blocking the Sergels torg stairs and confronting passersby.",
                latitude = 59.3324,
                longitude = 18.0628,
                categoryRaw = IncidentCategory.HARASSMENT.rawValue,
                severityRaw = IncidentSeverity.MEDIUM.rawValue,
                timestampEpochMs = hoursAgo(0.8),
                reportedBy = "Community",
                stillThereCount = 3
            ),
            Incident(
                id = "sample-stockholm-2",
                externalId = "sample-stockholm-2",
                title = "Followed from Stureplan toward Humlegården",
                details = "Individual followed two walkers along Sturegatan before turning back near the park.",
                latitude = 59.3364,
                longitude = 18.0734,
                categoryRaw = IncidentCategory.STALKING.rawValue,
                severityRaw = IncidentSeverity.HIGH.rawValue,
                timestampEpochMs = hoursAgo(1.4),
                reportedBy = "Anonymous",
                stillThereCount = 2
            ),
            Incident(
                id = "sample-stockholm-3",
                externalId = "sample-stockholm-3",
                title = "Broken streetlamps in Gamla Stan alley",
                details = "Several lamps out along Prästgatan creating a very dark stretch.",
                latitude = 59.3251,
                longitude = 18.0704,
                categoryRaw = IncidentCategory.POOR_LIGHTING.rawValue,
                severityRaw = IncidentSeverity.LOW.rawValue,
                timestampEpochMs = hoursAgo(2.2),
                reportedBy = "Community",
                stillThereCount = 5
            ),
            Incident(
                id = "sample-stockholm-4",
                externalId = "sample-stockholm-4",
                title = "Altercation outside Medborgarplatsen bar",
                details = "Security intervened in a heated fight by the square entrance.",
                latitude = 59.3144,
                longitude = 18.0721,
                categoryRaw = IncidentCategory.ASSAULT.rawValue,
                severityRaw = IncidentSeverity.HIGH.rawValue,
                timestampEpochMs = hoursAgo(2.8),
                reportedBy = "Anonymous",
                stillThereCount = 1,
                safeNowCount = 2
            ),
            Incident(
                id = "sample-stockholm-5",
                externalId = "sample-stockholm-5",
                title = "Suspicious loitering at Odenplan south entrance",
                details = "Small group watching commuters withdraw cash near the ATM.",
                latitude = 59.3426,
                longitude = 18.0499,
                categoryRaw = IncidentCategory.SUSPICIOUS_PRESENCE.rawValue,
                severityRaw = IncidentSeverity.MEDIUM.rawValue,
                timestampEpochMs = hoursAgo(3.5),
                reportedBy = "Community"
            ),
            Incident(
                id = "sample-stockholm-6",
                externalId = "sample-stockholm-6",
                title = "Platform disturbance at Slussen Metro",
                details = "Unruly passenger causing delays on northbound Green Line platform.",
                latitude = 59.3195,
                longitude = 18.0722,
                categoryRaw = IncidentCategory.TRANSIT_HAZARD.rawValue,
                severityRaw = IncidentSeverity.MEDIUM.rawValue,
                timestampEpochMs = hoursAgo(4.2),
                reportedBy = "Anonymous"
            ),
            Incident(
                id = "sample-stockholm-7",
                externalId = "sample-stockholm-7",
                title = "Dark footpath through Tantolunden",
                details = "Pathway toward Hornstull poorly lit after sunset.",
                latitude = 59.3138,
                longitude = 18.0428,
                categoryRaw = IncidentCategory.POOR_LIGHTING.rawValue,
                severityRaw = IncidentSeverity.LOW.rawValue,
                timestampEpochMs = hoursAgo(5.0),
                reportedBy = "Community"
            ),
            Incident(
                id = "sample-stockholm-8",
                externalId = "sample-stockholm-8",
                title = "Harassment near Fridhemsplan bus stop",
                details = "Verbal harassment reported near Fleminggatan bus shelter.",
                latitude = 59.3322,
                longitude = 18.0294,
                categoryRaw = IncidentCategory.HARASSMENT.rawValue,
                severityRaw = IncidentSeverity.MEDIUM.rawValue,
                timestampEpochMs = hoursAgo(6.3),
                reportedBy = "Anonymous"
            ),
            Incident(
                id = "sample-stockholm-9",
                externalId = "sample-stockholm-9",
                title = "Drink spiking warning on Nybrogatan",
                details = "Keep drinks covered around crowded bar areas on Nybrogatan.",
                latitude = 59.3358,
                longitude = 18.0778,
                categoryRaw = IncidentCategory.DRINK_SPIKING.rawValue,
                severityRaw = IncidentSeverity.HIGH.rawValue,
                timestampEpochMs = hoursAgo(7.1),
                reportedBy = "Community",
                stillThereCount = 4
            ),
            Incident(
                id = "sample-stockholm-10",
                externalId = "sample-stockholm-10",
                title = "Isolated underpass near Rålambshovsparken",
                details = "Low visibility beneath Västerbron pedestrian approach.",
                latitude = 59.3267,
                longitude = 18.0267,
                categoryRaw = IncidentCategory.POOR_LIGHTING.rawValue,
                severityRaw = IncidentSeverity.LOW.rawValue,
                timestampEpochMs = hoursAgo(8.4),
                reportedBy = "Anonymous"
            ),
            Incident(
                id = "sample-stockholm-11",
                externalId = "sample-stockholm-11",
                title = "Suspicious group near Sickla Udde tram stop",
                details = "Reported loitering around the Tvärbanan shelter.",
                latitude = 59.3025,
                longitude = 18.1095,
                categoryRaw = IncidentCategory.SUSPICIOUS_PRESENCE.rawValue,
                severityRaw = IncidentSeverity.LOW.rawValue,
                timestampEpochMs = hoursAgo(9.2),
                reportedBy = "Community"
            ),
            Incident(
                id = "sample-stockholm-12",
                externalId = "sample-stockholm-12",
                title = "Pickpocketing alert at Hötorget",
                details = "Multiple reports near the metro escalators during evening rush.",
                latitude = 59.3353,
                longitude = 18.0631,
                categoryRaw = IncidentCategory.OTHER.rawValue,
                severityRaw = IncidentSeverity.MEDIUM.rawValue,
                timestampEpochMs = hoursAgo(10.5),
                reportedBy = "Community"
            ),
            Incident(
                id = "sample-stockholm-13",
                externalId = "sample-stockholm-13",
                title = "Confrontation near Skanstull overpass",
                details = "Loud argument escalating near Götgatan south.",
                latitude = 59.3079,
                longitude = 18.0762,
                categoryRaw = IncidentCategory.HARASSMENT.rawValue,
                severityRaw = IncidentSeverity.MEDIUM.rawValue,
                timestampEpochMs = hoursAgo(14.0),
                reportedBy = "Anonymous"
            ),
            Incident(
                id = "sample-stockholm-14",
                externalId = "sample-stockholm-14",
                title = "Bus terminal disturbance in Kista",
                details = "Security guards called to Kista Centrum bus bays.",
                latitude = 59.4032,
                longitude = 17.9445,
                categoryRaw = IncidentCategory.TRANSIT_HAZARD.rawValue,
                severityRaw = IncidentSeverity.MEDIUM.rawValue,
                timestampEpochMs = hoursAgo(18.0),
                reportedBy = "Community"
            )
        )
    }
}
