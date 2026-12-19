package app.havn.incidentreporter

import android.app.Application
import app.havn.incidentreporter.data.local.HavnDatabase
import app.havn.incidentreporter.data.local.PreferencesRepository
import app.havn.incidentreporter.data.remote.PoliceApiService
import app.havn.incidentreporter.data.remote.SLTransitService
import app.havn.incidentreporter.data.remote.SafeRouteService
import app.havn.incidentreporter.data.remote.SupabaseService
import app.havn.incidentreporter.service.FakeCallService
import app.havn.incidentreporter.service.LocationService
import app.havn.incidentreporter.service.NotificationService
import app.havn.incidentreporter.service.SafetyTimerService
import app.havn.incidentreporter.service.VoiceMemoService
import org.maplibre.android.MapLibre

class AppContainer(application: Application) {
    val database = HavnDatabase.getInstance(application)
    val incidentDao = database.incidentDao()
    val prefs = PreferencesRepository(application)

    val notificationService = NotificationService(application)
    val locationService = LocationService(application, notificationService)
    val policeApiService = PoliceApiService(incidentDao)
    val slTransitService = SLTransitService()
    val safeRouteService = SafeRouteService(slTransitService)
    val supabaseService = SupabaseService(prefs, incidentDao)
    val safetyTimerService = SafetyTimerService(application, prefs, supabaseService, notificationService)
    val fakeCallService = FakeCallService(application)
    val voiceMemoService = VoiceMemoService(application)
}

class HavnApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        container = AppContainer(this)
    }
}
