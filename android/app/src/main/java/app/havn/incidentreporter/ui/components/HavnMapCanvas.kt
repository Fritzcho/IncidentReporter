package app.havn.incidentreporter.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.havn.incidentreporter.model.Incident
import app.havn.incidentreporter.model.IncidentCategory
import app.havn.incidentreporter.model.IncidentDecayStatus
import app.havn.incidentreporter.model.IncidentSeverity
import app.havn.incidentreporter.model.LatLng
import app.havn.incidentreporter.model.RouteMode
import app.havn.incidentreporter.model.SafeHaven
import app.havn.incidentreporter.model.SafeHavenCategory
import app.havn.incidentreporter.model.SafeRoutePlan
import app.havn.incidentreporter.model.TransitMode
import app.havn.incidentreporter.model.TransitSafetyAlert
import app.havn.incidentreporter.model.TransitServiceStatus
import app.havn.incidentreporter.model.TransitStop
import app.havn.incidentreporter.model.TransitStopSummary
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng as MlLatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.BackgroundLayer
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import kotlin.math.roundToInt

private const val STYLE_LIGHT_VECTOR = "https://tiles.openfreemap.org/styles/liberty"
private const val STYLE_DARK_VECTOR = "https://basemaps.cartocdn.com/gl/dark-matter-gl-style/style.json"
private const val STYLE_SATELLITE_JSON = """
{
  "version": 8,
  "sources": {
    "esri-satellite": {
      "type": "raster",
      "tiles": [
        "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"
      ],
      "tileSize": 256,
      "maxzoom": 19
    }
  },
  "layers": [
    {
      "id": "esri-satellite-layer",
      "type": "raster",
      "source": "esri-satellite"
    }
  ]
}
"""

private const val SRC_ROUTE_ALT = "havn-route-alt-src"
private const val SRC_ROUTE_MAIN = "havn-route-main-src"
private const val SRC_HAVENS = "havn-havens-src"
private const val SRC_TRANSIT_STOPS = "havn-transit-stops-src"
private const val SRC_TRANSIT_ALERTS = "havn-transit-alerts-src"
private const val SRC_INCIDENTS = "havn-incidents-src"
private const val SRC_USER = "havn-user-src"

private const val LAYER_ROUTE_ALT = "havn-route-alt-layer"
private const val LAYER_ROUTE_CASING = "havn-route-casing-layer"
private const val LAYER_ROUTE_MAIN = "havn-route-main-layer"
private const val LAYER_HAVENS = "havn-havens-layer"
private const val LAYER_TRANSIT_STOPS = "havn-transit-stops-layer"
private const val LAYER_TRANSIT_ALERTS = "havn-transit-alerts-layer"
private const val LAYER_INCIDENTS = "havn-incidents-layer"
private const val LAYER_USER_HALO = "havn-user-halo-layer"
private const val LAYER_USER_DOT = "havn-user-dot-layer"

@Composable
fun HavnMapCanvas(
    incidents: List<Incident>,
    ignoredKeys: Set<String>,
    safeHavens: List<SafeHaven>,
    showSafeHavens: Boolean,
    transitStops: List<TransitStop>,
    visibleTransitSummaries: List<TransitStopSummary>,
    showTransitStops: Boolean,
    transitAlerts: List<TransitSafetyAlert>,
    userLocation: LatLng?,
    isSatelliteStyle: Boolean,
    activeRoutePlan: SafeRoutePlan?,
    selectedRouteMode: RouteMode,
    recenterTrigger: Int,
    resetNorthTrigger: Int = 0,
    isMapActive: Boolean = true,
    onIncidentClick: (Incident) -> Unit,
    onSafeHavenClick: (SafeHaven) -> Unit,
    onTransitStopClick: (TransitStopSummary) -> Unit,
    onTransitAlertClick: (TransitSafetyAlert) -> Unit,
    onBoundsChanged: (north: Double, south: Double, east: Double, west: Double) -> Unit,
    onCameraOrientationChanged: (bearing: Double, tilt: Double) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDark = isSystemInDarkTheme()

    val latestIncidents by rememberUpdatedState(incidents)
    val latestHavens by rememberUpdatedState(safeHavens)
    val latestTransitAlerts by rememberUpdatedState(transitAlerts)
    val latestTransitStops by rememberUpdatedState(transitStops)
    val latestTransitSummaries by rememberUpdatedState(visibleTransitSummaries)
    val latestIsMapActive by rememberUpdatedState(isMapActive)

    val latestOnIncidentClick by rememberUpdatedState(onIncidentClick)
    val latestOnHavenClick by rememberUpdatedState(onSafeHavenClick)
    val latestOnTransitStopClick by rememberUpdatedState(onTransitStopClick)
    val latestOnTransitAlertClick by rememberUpdatedState(onTransitAlertClick)
    val latestOnBoundsChanged by rememberUpdatedState(onBoundsChanged)
    val latestOnCameraOrientationChanged by rememberUpdatedState(onCameraOrientationChanged)

    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReadyVersion by remember { mutableStateOf(0) }
    // Track registered image keys in Kotlin so we never call style.getImage() (which copies a Bitmap over JNI)
    val registeredImageKeys = remember { HashSet<String>() }
    // Cache static SafeHaven & Transit pin bitmaps across style switches (light/dark/satellite)
    val staticPinBitmaps = remember(density) { HashMap<String, Bitmap>() }
    var lastReportedBearing by remember { mutableStateOf(0.0) }
    var lastReportedTilt by remember { mutableStateOf(0.0) }

    val mapView = remember {
        MapView(context).apply { onCreate(null) }
    }

    // Pause MapLibre's GL render loop when the user is on Alerts / My Page / Settings
    LaunchedEffect(mapView, isMapActive) {
        if (isMapActive) {
            mapView.onResume()
        } else {
            mapView.onPause()
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> if (latestIsMapActive) mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        mapView.onStart()
        if (latestIsMapActive) mapView.onResume()

        mapView.getMapAsync { map ->
            mapRef = map
            map.uiSettings.apply {
                isCompassEnabled = false
                isAttributionEnabled = false
                isLogoEnabled = false
                isRotateGesturesEnabled = true
                isTiltGesturesEnabled = true
            }
            map.cameraPosition = CameraPosition.Builder()
                .target(MlLatLng(LatLng.STOCKHOLM_CENTER.latitude, LatLng.STOCKHOLM_CENTER.longitude))
                .zoom(13.8)
                .build()

            map.addOnCameraMoveListener {
                val pos = map.cameraPosition
                if (kotlin.math.abs(pos.bearing - lastReportedBearing) >= 0.5 ||
                    kotlin.math.abs(pos.tilt - lastReportedTilt) >= 0.5
                ) {
                    lastReportedBearing = pos.bearing
                    lastReportedTilt = pos.tilt
                    latestOnCameraOrientationChanged(pos.bearing, pos.tilt)
                }
            }

            map.addOnCameraIdleListener {
                val pos = map.cameraPosition
                if (pos.bearing != lastReportedBearing || pos.tilt != lastReportedTilt) {
                    lastReportedBearing = pos.bearing
                    lastReportedTilt = pos.tilt
                    latestOnCameraOrientationChanged(pos.bearing, pos.tilt)
                }
                val region = map.projection.visibleRegion.latLngBounds
                latestOnBoundsChanged(
                    region.latitudeNorth,
                    region.latitudeSouth,
                    region.longitudeEast,
                    region.longitudeWest
                )
            }

            map.addOnMapClickListener { point ->
                val screenPt = map.projection.toScreenLocation(point)
                val pad = 26f * density
                val hitRect = RectF(screenPt.x - pad, screenPt.y - pad, screenPt.x + pad, screenPt.y + pad)

                val incFeatures = map.queryRenderedFeatures(hitRect, LAYER_INCIDENTS)
                if (incFeatures.isNotEmpty()) {
                    val id = incFeatures.first().getStringProperty("id")
                    latestIncidents.firstOrNull { it.id == id }?.let {
                        latestOnIncidentClick(it)
                        return@addOnMapClickListener true
                    }
                }

                val alertFeatures = map.queryRenderedFeatures(hitRect, LAYER_TRANSIT_ALERTS)
                if (alertFeatures.isNotEmpty()) {
                    val id = alertFeatures.first().getStringProperty("id")
                    latestTransitAlerts.firstOrNull { it.id == id }?.let {
                        latestOnTransitAlertClick(it)
                        return@addOnMapClickListener true
                    }
                }

                val havenFeatures = map.queryRenderedFeatures(hitRect, LAYER_HAVENS)
                if (havenFeatures.isNotEmpty()) {
                    val id = havenFeatures.first().getStringProperty("id")
                    latestHavens.firstOrNull { it.id == id }?.let {
                        latestOnHavenClick(it)
                        return@addOnMapClickListener true
                    }
                }

                val stopFeatures = map.queryRenderedFeatures(hitRect, LAYER_TRANSIT_STOPS)
                if (stopFeatures.isNotEmpty()) {
                    val id = stopFeatures.first().getNumberProperty("id")?.toInt()
                    val allStops = (latestTransitStops.map {
                        TransitStopSummary(it.id, it.name, null, it.coordinate, it.modes)
                    } + latestTransitSummaries).distinctBy { it.id }
                    allStops.firstOrNull { it.id == id }?.let {
                        latestOnTransitStopClick(it)
                        return@addOnMapClickListener true
                    }
                }
                false
            }
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    LaunchedEffect(mapRef, isSatelliteStyle, isDark) {
        val map = mapRef ?: return@LaunchedEffect
        // Pre-render static SafeHaven & Transit bitmaps off the main thread once per density
        val preRenderedStatic = withContext(Dispatchers.Default) {
            if (staticPinBitmaps.isEmpty()) {
                val built = HashMap<String, Bitmap>()
                SafeHavenCategory.entries.forEach { cat ->
                    built["ios-haven-${cat.name}"] = drawIosSafeHavenPin(density, cat)
                }
                TransitMode.entries.forEach { mode ->
                    built["ios-transit-near-${mode.name}-run"] = drawIosTransitNearPin(density, mode, isRunning = true)
                    built["ios-transit-near-${mode.name}-warn"] = drawIosTransitNearPin(density, mode, isRunning = false)
                    built["ios-transit-mini-${mode.name}"] = drawIosTransitMiniPin(density, mode)
                }
                built
            } else {
                emptyMap()
            }
        }
        if (preRenderedStatic.isNotEmpty()) {
            staticPinBitmaps.putAll(preRenderedStatic)
        }
        val builder = when {
            isSatelliteStyle -> Style.Builder().fromJson(STYLE_SATELLITE_JSON)
            isDark -> Style.Builder().fromUri(STYLE_DARK_VECTOR)
            else -> Style.Builder().fromUri(STYLE_LIGHT_VECTOR)
        }
        map.setStyle(builder) { style ->
            registeredImageKeys.clear()
            if (isDark && !isSatelliteStyle) {
                applySlateGreyDarkPalette(style)
            }
            registerMapImagesAndLayers(style, isDark, staticPinBitmaps, registeredImageKeys)
            styleReadyVersion++
        }
    }

    LaunchedEffect(mapRef, recenterTrigger) {
        val map = mapRef ?: return@LaunchedEffect
        if (recenterTrigger > 0) {
            val target = userLocation ?: LatLng.STOCKHOLM_CENTER
            map.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(MlLatLng(target.latitude, target.longitude))
                        .zoom(15.2)
                        .build()
                ),
                450
            )
        }
    }

    LaunchedEffect(mapRef, resetNorthTrigger) {
        val map = mapRef ?: return@LaunchedEffect
        if (resetNorthTrigger > 0) {
            val current = map.cameraPosition
            map.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder(current)
                        .bearing(0.0)
                        .tilt(0.0)
                        .build()
                ),
                350
            )
        }
    }

    LaunchedEffect(mapRef, activeRoutePlan) {
        val map = mapRef ?: return@LaunchedEffect
        val plan = activeRoutePlan ?: return@LaunchedEffect
        val pts = plan.recommended.polyline
        if (pts.size >= 2) {
            val boundsBuilder = LatLngBounds.Builder()
            pts.forEach { boundsBuilder.include(MlLatLng(it.latitude, it.longitude)) }
            runCatching {
                val padH = (48f * density).roundToInt()
                val padTop = (136f * density).roundToInt()
                val padBottom = (210f * density).roundToInt()
                map.animateCamera(
                    CameraUpdateFactory.newLatLngBounds(boundsBuilder.build(), padH, padTop, padH, padBottom),
                    500
                )
            }
        }
    }

    // 1. Routes
    LaunchedEffect(styleReadyVersion, activeRoutePlan, selectedRouteMode) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        val (altCollection, mainCollection) = withContext(Dispatchers.Default) {
            val altFeatures = mutableListOf<Feature>()
            val mainFeatures = mutableListOf<Feature>()
            if (activeRoutePlan != null) {
                if (selectedRouteMode == RouteMode.WALK) {
                    activeRoutePlan.alternatives.forEach { alt ->
                        if (alt.polyline.size >= 2) {
                            altFeatures += Feature.fromGeometry(
                                LineString.fromLngLats(alt.polyline.map { Point.fromLngLat(it.longitude, it.latitude) })
                            )
                        }
                    }
                    if (activeRoutePlan.recommended.polyline.size >= 2) {
                        val f = Feature.fromGeometry(
                            LineString.fromLngLats(activeRoutePlan.recommended.polyline.map { Point.fromLngLat(it.longitude, it.latitude) })
                        )
                        f.addStringProperty("color", "#22C55E")
                        mainFeatures += f
                    }
                } else {
                    activeRoutePlan.transitTrips.firstOrNull()?.trip?.legs?.forEach { leg ->
                        if (leg.coordinates.size >= 2) {
                            val f = Feature.fromGeometry(
                                LineString.fromLngLats(leg.coordinates.map { Point.fromLngLat(it.longitude, it.latitude) })
                            )
                            val hex = leg.mode?.let { String.format("#%06X", 0xFFFFFF and it.tintColor.toArgb()) } ?: "#22C55E"
                            f.addStringProperty("color", hex)
                            mainFeatures += f
                        }
                    }
                }
            }
            FeatureCollection.fromFeatures(altFeatures) to FeatureCollection.fromFeatures(mainFeatures)
        }
        style.getSourceAs<GeoJsonSource>(SRC_ROUTE_ALT)?.setGeoJson(altCollection)
        style.getSourceAs<GeoJsonSource>(SRC_ROUTE_MAIN)?.setGeoJson(mainCollection)
    }

    // 2. Safe Havens (per-category gradient circle + bottom green checkmark matching iOS)
    LaunchedEffect(styleReadyVersion, safeHavens, showSafeHavens) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        val havenCollection = withContext(Dispatchers.Default) {
            val havenFeatures = if (showSafeHavens) {
                safeHavens.map { h ->
                    Feature.fromGeometry(Point.fromLngLat(h.coordinate.longitude, h.coordinate.latitude)).apply {
                        addStringProperty("id", h.id)
                        addStringProperty("icon", "ios-haven-${h.category.name}")
                    }
                }
            } else emptyList()
            FeatureCollection.fromFeatures(havenFeatures)
        }
        style.getSourceAs<GeoJsonSource>(SRC_HAVENS)?.setGeoJson(havenCollection)
    }

    // 3. Transit Stops (nearest with status dot + zoomed-in compact circles matching iOS)
    LaunchedEffect(styleReadyVersion, transitStops, visibleTransitSummaries, showTransitStops) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        val stopCollection = withContext(Dispatchers.Default) {
            val stopFeatures = if (showTransitStops) {
                val nearestById = transitStops.associateBy { it.id }
                val combined = (transitStops.map {
                    TransitStopSummary(it.id, it.name, null, it.coordinate, it.modes)
                } + visibleTransitSummaries).distinctBy { it.id }

                combined.map { s ->
                    val mode = s.modes.firstOrNull() ?: TransitMode.METRO
                    val live = nearestById[s.id]
                    val iconKey = if (live != null) {
                        val running = live.status() is TransitServiceStatus.Running
                        "ios-transit-near-${mode.name}-${if (running) "run" else "warn"}"
                    } else {
                        "ios-transit-mini-${mode.name}"
                    }
                    Feature.fromGeometry(Point.fromLngLat(s.coordinate.longitude, s.coordinate.latitude)).apply {
                        addNumberProperty("id", s.id)
                        addStringProperty("icon", iconKey)
                    }
                }
            } else emptyList()
            FeatureCollection.fromFeatures(stopFeatures)
        }
        style.getSourceAs<GeoJsonSource>(SRC_TRANSIT_STOPS)?.setGeoJson(stopCollection)
    }

    // 4. SL Transit Safety Alerts (warning triangle + bottom-right mode badge matching iOS)
    LaunchedEffect(styleReadyVersion, transitAlerts, ignoredKeys) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        val knownKeysSnapshot = HashSet(registeredImageKeys)
        val (newImages, alertCollection) = withContext(Dispatchers.Default) {
            data class AlertPinSpec(val key: String, val alert: TransitSafetyAlert, val mode: TransitMode, val ignored: Boolean)
            val specs = transitAlerts.map { a ->
                val ignored = a.ignoreKey in ignoredKeys
                val mode = a.modes.firstOrNull() ?: TransitMode.METRO
                val iconKey = if (ignored) "ios-alert-ignored" else "ios-alert-${a.severity.name}-${mode.name}"
                AlertPinSpec(iconKey, a, mode, ignored)
            }
            val missingSpecs = specs.distinctBy { it.key }.filter { it.key !in knownKeysSnapshot }
            val rendered = missingSpecs.map { spec ->
                spec.key to drawIosTransitAlertPin(density, spec.alert.severity, spec.mode, ignored = spec.ignored)
            }
            val features = specs.map { spec ->
                Feature.fromGeometry(Point.fromLngLat(spec.alert.coordinate.longitude, spec.alert.coordinate.latitude)).apply {
                    addStringProperty("id", spec.alert.id)
                    addStringProperty("icon", spec.key)
                }
            }
            rendered to FeatureCollection.fromFeatures(features)
        }
        if (!style.isFullyLoaded) return@LaunchedEffect
        newImages.forEach { (key, bmp) ->
            style.addImage(key, bmp)
            registeredImageKeys.add(key)
        }
        style.getSourceAs<GeoJsonSource>(SRC_TRANSIT_ALERTS)?.setGeoJson(alertCollection)
    }

    // 5. Incidents (exact iOS IncidentAnnotationView: category gradient circle, white border,
    //    top-right white+blue-shield police badge, bottom 8dp severity dot, pulse halo for recent high)
    LaunchedEffect(styleReadyVersion, incidents, ignoredKeys) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        val knownKeysSnapshot = HashSet(registeredImageKeys)
        val (newImages, incidentCollection) = withContext(Dispatchers.Default) {
            data class IncidentPinSpec(
                val key: String,
                val inc: Incident,
                val pulse: Boolean,
                val ignored: Boolean,
                val decay: IncidentDecayStatus
            )
            val nowMs = System.currentTimeMillis()
            val specs = incidents.map { inc ->
                val ignored = inc.ignoreKey in ignoredKeys
                val decay = inc.decayStatus(nowMs)
                val pulse = !ignored && decay == IncidentDecayStatus.RECENT && inc.severity == IncidentSeverity.HIGH
                val iconKey = "ios-inc-${inc.category.name}-${inc.severity.name}-${inc.isPoliceReport}-$pulse-$ignored-${decay.name}"
                IncidentPinSpec(iconKey, inc, pulse, ignored, decay)
            }
            val missingSpecs = specs.distinctBy { it.key }.filter { it.key !in knownKeysSnapshot }
            val rendered = missingSpecs.map { spec ->
                spec.key to drawIosIncidentPin(
                    density = density,
                    category = spec.inc.category,
                    severity = spec.inc.severity,
                    isPolice = spec.inc.isPoliceReport,
                    pulseHalo = spec.pulse,
                    ignored = spec.ignored,
                    alphaFactor = if (spec.ignored) 0.42f else spec.decay.pinAlpha
                )
            }
            val features = specs.map { spec ->
                Feature.fromGeometry(Point.fromLngLat(spec.inc.longitude, spec.inc.latitude)).apply {
                    addStringProperty("id", spec.inc.id)
                    addStringProperty("icon", spec.key)
                }
            }
            rendered to FeatureCollection.fromFeatures(features)
        }
        if (!style.isFullyLoaded) return@LaunchedEffect
        newImages.forEach { (key, bmp) ->
            style.addImage(key, bmp)
            registeredImageKeys.add(key)
        }
        style.getSourceAs<GeoJsonSource>(SRC_INCIDENTS)?.setGeoJson(incidentCollection)
    }

    // 6. User Location
    LaunchedEffect(styleReadyVersion, userLocation) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        val userFeatures = userLocation?.let {
            listOf(Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude)))
        } ?: emptyList()
        style.getSourceAs<GeoJsonSource>(SRC_USER)?.setGeoJson(FeatureCollection.fromFeatures(userFeatures))
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

@Composable
fun GuardianTrackMapCanvas(
    currentLocation: LatLng?,
    breadcrumbs: List<LatLng>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }

    val mapView = remember { MapView(context).apply { onCreate(null) } }

    DisposableEffect(mapView) {
        mapView.onStart()
        mapView.onResume()
        mapView.getMapAsync { map ->
            mapRef = map
            map.uiSettings.isAttributionEnabled = false
            map.uiSettings.isLogoEnabled = false
            map.cameraPosition = CameraPosition.Builder()
                .target(MlLatLng(LatLng.STOCKHOLM_CENTER.latitude, LatLng.STOCKHOLM_CENTER.longitude))
                .zoom(14.5)
                .build()
            val url = if (isDark) STYLE_DARK_VECTOR else STYLE_LIGHT_VECTOR
            map.setStyle(Style.Builder().fromUri(url)) { style ->
                if (isDark) applySlateGreyDarkPalette(style)
                style.addSource(GeoJsonSource("guardian-path"))
                style.addSource(GeoJsonSource("guardian-pos"))
                style.addLayer(
                    LineLayer("guardian-path-layer", "guardian-path").withProperties(
                        PropertyFactory.lineColor("#3B82F6"),
                        PropertyFactory.lineWidth(5f),
                        PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                        PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
                    )
                )
                style.addLayer(
                    CircleLayer("guardian-pos-layer", "guardian-pos").withProperties(
                        PropertyFactory.circleColor("#2563EB"),
                        PropertyFactory.circleRadius(8f),
                        PropertyFactory.circleStrokeColor("#FFFFFF"),
                        PropertyFactory.circleStrokeWidth(3f)
                    )
                )
                styleReady = true
            }
        }
        onDispose {
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    LaunchedEffect(styleReady, currentLocation, breadcrumbs) {
        val map = mapRef ?: return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        if (!styleReady || !style.isFullyLoaded) return@LaunchedEffect

        val pathList = if (breadcrumbs.size >= 2) {
            listOf(Feature.fromGeometry(LineString.fromLngLats(breadcrumbs.map { Point.fromLngLat(it.longitude, it.latitude) })))
        } else emptyList()
        style.getSourceAs<GeoJsonSource>("guardian-path")?.setGeoJson(FeatureCollection.fromFeatures(pathList))

        val posList = currentLocation?.let {
            listOf(Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude)))
        } ?: emptyList()
        style.getSourceAs<GeoJsonSource>("guardian-pos")?.setGeoJson(FeatureCollection.fromFeatures(posList))

        currentLocation?.let {
            map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(MlLatLng(it.latitude, it.longitude), 15.5),
                400
            )
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

private fun applySlateGreyDarkPalette(style: Style) {
    style.layers.forEach { layer ->
        val id = layer.id.lowercase()
        when (layer) {
            is BackgroundLayer -> layer.setProperties(PropertyFactory.backgroundColor("#2A3036"))
            is FillLayer -> when {
                id.contains("water") -> layer.setProperties(PropertyFactory.fillColor("#1F2C39"))
                id.contains("park") || id.contains("green") || id.contains("wood") || id.contains("grass") || id.contains("landcover") ->
                    layer.setProperties(PropertyFactory.fillColor("#2B3933"))
                id.contains("building") -> layer.setProperties(PropertyFactory.fillColor("#353D45"))
                id.contains("landuse") || id.contains("earth") || id.contains("residential") ->
                    layer.setProperties(PropertyFactory.fillColor("#2E353C"))
            }
            is LineLayer -> when {
                id.contains("motorway") || id.contains("trunk") || id.contains("highway") ->
                    layer.setProperties(PropertyFactory.lineColor("#566370"))
                id.contains("primary") || id.contains("secondary") || id.contains("major") ->
                    layer.setProperties(PropertyFactory.lineColor("#4B5763"))
                id.contains("road") || id.contains("street") || id.contains("minor") || id.contains("path") ->
                    layer.setProperties(PropertyFactory.lineColor("#3E4852"))
                id.contains("water") || id.contains("river") ->
                    layer.setProperties(PropertyFactory.lineColor("#1F2C39"))
                id.contains("boundary") ->
                    layer.setProperties(PropertyFactory.lineColor("#525E69"))
            }
            is SymbolLayer -> if (id.contains("label") || id.contains("place") || id.contains("road") || id.contains("poi")) {
                layer.setProperties(
                    PropertyFactory.textColor("#D8E0E8"),
                    PropertyFactory.textHaloColor("#242A30"),
                    PropertyFactory.textHaloWidth(1.2f)
                )
            }
        }
    }
}

private fun registerMapImagesAndLayers(
    style: Style,
    isDark: Boolean,
    staticPinBitmaps: Map<String, Bitmap>,
    registeredImageKeys: MutableSet<String>
) {
    // Register pre-rendered Safe Haven & Transit Stop pins (drawn off main thread)
    staticPinBitmaps.forEach { (key, bmp) ->
        style.addImage(key, bmp)
        registeredImageKeys.add(key)
    }

    listOf(
        SRC_ROUTE_ALT,
        SRC_ROUTE_MAIN,
        SRC_HAVENS,
        SRC_TRANSIT_STOPS,
        SRC_TRANSIT_ALERTS,
        SRC_INCIDENTS,
        SRC_USER
    ).forEach { id ->
        if (style.getSource(id) == null) style.addSource(GeoJsonSource(id))
    }

    style.addLayer(
        LineLayer(LAYER_ROUTE_ALT, SRC_ROUTE_ALT).withProperties(
            PropertyFactory.lineColor("#94A3B8"),
            PropertyFactory.lineOpacity(0.6f),
            PropertyFactory.lineWidth(4.5f),
            PropertyFactory.lineDasharray(arrayOf(2f, 2f)),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND)
        )
    )
    style.addLayer(
        LineLayer(LAYER_ROUTE_CASING, SRC_ROUTE_MAIN).withProperties(
            PropertyFactory.lineColor(if (isDark) "#1E242C" else "#FFFFFF"),
            PropertyFactory.lineWidth(9f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )
    style.addLayer(
        LineLayer(LAYER_ROUTE_MAIN, SRC_ROUTE_MAIN).withProperties(
            PropertyFactory.lineColor(Expression.get("color")),
            PropertyFactory.lineWidth(5.5f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )
    style.addLayer(
        SymbolLayer(LAYER_TRANSIT_STOPS, SRC_TRANSIT_STOPS).withProperties(
            PropertyFactory.iconImage(Expression.get("icon")),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true)
        )
    )
    style.addLayer(
        SymbolLayer(LAYER_HAVENS, SRC_HAVENS).withProperties(
            PropertyFactory.iconImage(Expression.get("icon")),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true)
        )
    )
    style.addLayer(
        SymbolLayer(LAYER_TRANSIT_ALERTS, SRC_TRANSIT_ALERTS).withProperties(
            PropertyFactory.iconImage(Expression.get("icon")),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true)
        )
    )
    style.addLayer(
        SymbolLayer(LAYER_INCIDENTS, SRC_INCIDENTS).withProperties(
            PropertyFactory.iconImage(Expression.get("icon")),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true)
        )
    )
    style.addLayer(
        CircleLayer(LAYER_USER_HALO, SRC_USER).withProperties(
            PropertyFactory.circleColor("#60A5FA"),
            PropertyFactory.circleOpacity(0.28f),
            PropertyFactory.circleRadius(20f)
        )
    )
    style.addLayer(
        CircleLayer(LAYER_USER_DOT, SRC_USER).withProperties(
            PropertyFactory.circleColor("#2563EB"),
            PropertyFactory.circleRadius(8.5f),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(3f)
        )
    )
}

// MARK: - iOS-Faithful Pin Renderers

private fun verticalGradientPaint(topY: Float, bottomY: Float, baseColor: Int, alpha: Int): Paint {
    val light = blendColor(baseColor, Color.WHITE, 0.18f)
    val dark = blendColor(baseColor, Color.BLACK, 0.12f)
    return Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, topY, 0f, bottomY, light, dark, Shader.TileMode.CLAMP)
        this.alpha = alpha
    }
}

private fun blendColor(c1: Int, c2: Int, ratio: Float): Int {
    val inv = 1f - ratio
    val r = (Color.red(c1) * inv + Color.red(c2) * ratio).roundToInt()
    val g = (Color.green(c1) * inv + Color.green(c2) * ratio).roundToInt()
    val b = (Color.blue(c1) * inv + Color.blue(c2) * ratio).roundToInt()
    return Color.rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
}

private fun severityColorInt(severity: IncidentSeverity): Int = when (severity) {
    IncidentSeverity.HIGH -> 0xFFEF4444.toInt()
    IncidentSeverity.MEDIUM -> 0xFFF97316.toInt()
    IncidentSeverity.LOW -> 0xFFD97706.toInt()
}

/**
 * Matches iOS `IncidentAnnotationView`:
 * - 38dp circle with category gradient + 2dp white border + subtle colored shadow
 * - Optional translucent pulse halo for recent high-severity incidents
 * - Top-right 16dp white circle with blue shield for Police reports
 * - Bottom 8dp severity dot with 1dp white stroke
 */
private fun drawIosIncidentPin(
    density: Float,
    category: IncidentCategory,
    severity: IncidentSeverity,
    isPolice: Boolean,
    pulseHalo: Boolean,
    ignored: Boolean,
    alphaFactor: Float
): Bitmap {
    val w = (58f * density).roundToInt()
    val h = (68f * density).roundToInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    val cx = w / 2f
    val circleD = 38f * density
    val r = circleD / 2f
    val cy = 28f * density
    val alpha = (alphaFactor * 255).roundToInt().coerceIn(80, 255)
    val baseColor = if (ignored) 0xFF94A3B8.toInt() else category.tintColor.toArgb()

    // 1. Recent High-Danger outer halo ring (matches iOS concentric pulse ring)
    if (pulseHalo) {
        val haloR = r + 7f * density
        canvas.drawCircle(cx, cy, haloR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            this.alpha = 48
        })
        canvas.drawCircle(cx, cy, haloR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            this.alpha = 140
            style = Paint.Style.STROKE
            strokeWidth = 2f * density
        })
    }

    // 2. Soft colored shadow
    canvas.drawCircle(cx, cy + 2.5f * density, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = baseColor
        this.alpha = (alpha * 0.35f).roundToInt()
    })

    // 3. Main category gradient circle
    canvas.drawCircle(cx, cy, r, verticalGradientPaint(cy - r, cy + r, baseColor, alpha))

    // 4. Crisp 2dp white stroke
    canvas.drawCircle(cx, cy, r - 1f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        this.alpha = alpha
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
    })

    // 5. White category glyph
    drawCategoryGlyph(canvas, cx, cy, r * 0.56f, density, category, alpha)

    // 6. Top-right Police Shield badge (16dp white circle + blue shield)
    if (isPolice) {
        val bx = cx + r * 0.72f
        val by = cy - r * 0.72f
        val br = 8.5f * density
        canvas.drawCircle(bx, by, br, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.alpha = alpha
        })
        drawShieldPath(canvas, bx, by, br * 0.62f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF2563EB.toInt()
            this.alpha = alpha
        })
    }

    // 7. Bottom 8dp severity dot with 1dp white stroke (4dp below circle)
    val dotY = cy + r + 8f * density
    val dotR = 4.2f * density
    val sevColor = if (ignored) 0xFF94A3B8.toInt() else severityColorInt(severity)
    canvas.drawCircle(cx, dotY, dotR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = sevColor
        this.alpha = alpha
    })
    canvas.drawCircle(cx, dotY, dotR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        this.alpha = alpha
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
    })

    return bmp
}

/**
 * Matches iOS `SafeHavenAnnotationView`:
 * - 28dp circle with haven category gradient + 1.5dp white stroke + white icon
 * - Bottom small green checkmark circle
 */
private fun drawIosSafeHavenPin(density: Float, category: SafeHavenCategory): Bitmap {
    val w = (38f * density).roundToInt()
    val h = (44f * density).roundToInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    val cx = w / 2f
    val r = 14f * density
    val cy = 17f * density
    val baseColor = category.tintColor.toArgb()

    canvas.drawCircle(cx, cy + 1.5f * density, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = baseColor
        alpha = 90
    })
    canvas.drawCircle(cx, cy, r, verticalGradientPaint(cy - r, cy + r, baseColor, 255))
    canvas.drawCircle(cx, cy, r - 0.75f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * density
    })

    // White category glyph inside
    val u = r * 0.52f
    val whiteFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    val whiteStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
        strokeCap = Paint.Cap.ROUND
    }
    when (category) {
        SafeHavenCategory.PHARMACY, SafeHavenCategory.HOSPITAL -> {
            val bar = u * 0.28f
            canvas.drawRoundRect(RectF(cx - bar, cy - u * 0.78f, cx + bar, cy + u * 0.78f), bar, bar, whiteFill)
            canvas.drawRoundRect(RectF(cx - u * 0.78f, cy - bar, cx + u * 0.78f, cy + bar), bar, bar, whiteFill)
        }
        SafeHavenCategory.POLICE_STATION -> drawShieldPath(canvas, cx, cy, u * 0.85f, whiteFill)
        SafeHavenCategory.TRANSIT_HUB -> drawTransitIcon(canvas, cx, cy, u * 0.85f, whiteFill, whiteStroke)
        SafeHavenCategory.CONVENIENCE_STORE -> {
            canvas.drawRoundRect(RectF(cx - u * 0.68f, cy - u * 0.25f, cx + u * 0.68f, cy + u * 0.68f), 2f * density, 2f * density, whiteStroke)
            canvas.drawLine(cx - u * 0.82f, cy - u * 0.35f, cx + u * 0.82f, cy - u * 0.35f, whiteStroke)
        }
    }

    // Bottom green checkmark circle
    val checkY = cy + r + 5f * density
    val checkR = 4.6f * density
    canvas.drawCircle(cx, checkY, checkR + 1f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    canvas.drawCircle(cx, checkY, checkR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF16A34A.toInt() })
    val ck = Path().apply {
        moveTo(cx - 2.2f * density, checkY)
        lineTo(cx - 0.5f * density, checkY + 1.8f * density)
        lineTo(cx + 2.4f * density, checkY - 1.8f * density)
    }
    canvas.drawPath(ck, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 1.4f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    })

    return bmp
}

/**
 * Matches iOS `TransitAlertAnnotationView`:
 * Warning triangle filled with severity gradient + white `!` + bottom-right mode circle badge.
 */
private fun drawIosTransitAlertPin(
    density: Float,
    severity: IncidentSeverity,
    mode: TransitMode,
    ignored: Boolean
): Bitmap {
    val size = (44f * density).roundToInt()
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = size * 0.46f
    val topY = 5f * density
    val botY = size - 8f * density
    val halfW = 15f * density
    val alpha = if (ignored) 115 else 255
    val baseColor = if (ignored) 0xFF94A3B8.toInt() else severityColorInt(severity)

    val tri = Path().apply {
        moveTo(cx, topY)
        lineTo(cx + halfW, botY)
        lineTo(cx - halfW, botY)
        close()
    }
    canvas.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x44000000
        style = Paint.Style.FILL_AND_STROKE
        strokeWidth = 3f * density
        strokeJoin = Paint.Join.ROUND
    })
    canvas.drawPath(tri, verticalGradientPaint(topY, botY, baseColor, alpha).apply {
        style = Paint.Style.FILL_AND_STROKE
        strokeWidth = 3f * density
        strokeJoin = Paint.Join.ROUND
    })

    val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; this.alpha = alpha }
    canvas.drawRoundRect(RectF(cx - 1.8f * density, topY + 9f * density, cx + 1.8f * density, botY - 8.5f * density), 1.5f * density, 1.5f * density, white)
    canvas.drawCircle(cx, botY - 4.5f * density, 2f * density, white)

    // Bottom-right mode badge
    val bx = cx + halfW * 0.72f
    val by = botY - 1f * density
    val br = 7.5f * density
    canvas.drawCircle(bx, by, br, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; this.alpha = alpha })
    canvas.drawCircle(bx, by, br - 1.2f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (ignored) 0xFF94A3B8.toInt() else mode.tintColor.toArgb()
        this.alpha = alpha
    })
    drawTransitIcon(canvas, bx, by, br * 0.55f, white, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; this.alpha = alpha; style = Paint.Style.STROKE; strokeWidth = 1.2f * density
    })
    return bmp
}

/**
 * Matches iOS `TransitStopAnnotationView`:
 * 36dp rounded square (30% corner radius) with mode gradient + 2dp white border + top-right 11dp green/orange live status dot.
 */
private fun drawIosTransitNearPin(density: Float, mode: TransitMode, isRunning: Boolean): Bitmap {
    val px = (48f * density).roundToInt()
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    val boxSize = 34f * density
    val left = (px - boxSize) / 2f
    val top = (px - boxSize) / 2f + 2f * density
    val rect = RectF(left, top, left + boxSize, top + boxSize)
    val corner = boxSize * 0.30f
    val baseColor = mode.tintColor.toArgb()

    canvas.drawRoundRect(RectF(left, top + 2f * density, left + boxSize, top + boxSize + 2f * density), corner, corner, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = baseColor; alpha = 95
    })
    canvas.drawRoundRect(rect, corner, corner, verticalGradientPaint(top, top + boxSize, baseColor, 255))
    canvas.drawRoundRect(rect, corner, corner, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 2f * density
    })

    val whiteFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    val whiteStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 1.8f * density
    }
    drawTransitIcon(canvas, rect.centerX(), rect.centerY(), boxSize * 0.28f, whiteFill, whiteStroke)

    // Top-right green/orange status dot
    val dx = rect.right - 1f * density
    val dy = rect.top + 1f * density
    val dr = 5.5f * density
    canvas.drawCircle(dx, dy, dr, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    canvas.drawCircle(dx, dy, dr - 1.8f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isRunning) 0xFF22C55E.toInt() else 0xFFF97316.toInt()
    })
    return bmp
}

/**
 * Matches iOS `TransitStopMarkerIcon`:
 * 22dp white circle with shadow + 17dp colored inner circle + white transit glyph.
 */
private fun drawIosTransitMiniPin(density: Float, mode: TransitMode): Bitmap {
    val px = (28f * density).roundToInt()
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = px / 2f
    val cy = px / 2f
    val outerR = 11f * density
    val innerR = 8.5f * density

    canvas.drawCircle(cx, cy + 1f * density, outerR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x3A000000 })
    canvas.drawCircle(cx, cy, outerR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    canvas.drawCircle(cx, cy, innerR, verticalGradientPaint(cy - innerR, cy + innerR, mode.tintColor.toArgb(), 255))

    val whiteFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    val whiteStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 1.3f * density
    }
    drawTransitIcon(canvas, cx, cy, innerR * 0.56f, whiteFill, whiteStroke)
    return bmp
}

private fun drawShieldPath(canvas: Canvas, cx: Float, cy: Float, u: Float, paint: Paint) {
    val shield = Path().apply {
        moveTo(cx, cy - u * 0.95f)
        lineTo(cx + u * 0.80f, cy - u * 0.58f)
        lineTo(cx + u * 0.80f, cy + u * 0.08f)
        cubicTo(cx + u * 0.80f, cy + u * 0.62f, cx + u * 0.35f, cy + u * 0.92f, cx, cy + u * 1.05f)
        cubicTo(cx - u * 0.35f, cy + u * 0.92f, cx - u * 0.80f, cy + u * 0.62f, cx - u * 0.80f, cy + u * 0.08f)
        lineTo(cx - u * 0.80f, cy - u * 0.58f)
        close()
    }
    canvas.drawPath(shield, paint)
}

private fun drawTransitIcon(canvas: Canvas, cx: Float, cy: Float, u: Float, fill: Paint, stroke: Paint) {
    canvas.drawRoundRect(RectF(cx - u * 0.68f, cy - u * 0.85f, cx + u * 0.68f, cy + u * 0.65f), u * 0.25f, u * 0.25f, stroke)
    canvas.drawLine(cx - u * 0.52f, cy - u * 0.12f, cx + u * 0.52f, cy - u * 0.12f, stroke)
    canvas.drawCircle(cx - u * 0.28f, cy + u * 0.30f, u * 0.15f, fill)
    canvas.drawCircle(cx + u * 0.28f, cy + u * 0.30f, u * 0.15f, fill)
}

private fun drawCategoryGlyph(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    u: Float,
    density: Float,
    category: IncidentCategory,
    alpha: Int
) {
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; this.alpha = alpha }
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        this.alpha = alpha
        style = Paint.Style.STROKE
        strokeWidth = 2.1f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    when (category) {
        IncidentCategory.HARASSMENT -> {
            // Megaphone silhouette
            val cone = Path().apply {
                moveTo(cx - u * 0.65f, cy - u * 0.15f)
                lineTo(cx + u * 0.62f, cy - u * 0.65f)
                lineTo(cx + u * 0.62f, cy + u * 0.50f)
                lineTo(cx - u * 0.65f, cy + u * 0.18f)
                close()
            }
            canvas.drawPath(cone, fill)
            canvas.drawLine(cx - u * 0.42f, cy + u * 0.15f, cx - u * 0.28f, cy + u * 0.72f, stroke)
        }
        IncidentCategory.ASSAULT -> {
            // Raised hand / stop palm
            canvas.drawRoundRect(RectF(cx - u * 0.46f, cy - u * 0.15f, cx + u * 0.46f, cy + u * 0.68f), u * 0.25f, u * 0.25f, fill)
            for (dx in listOf(-0.32f, -0.10f, 0.12f, 0.34f)) {
                canvas.drawLine(cx + u * dx, cy - u * 0.05f, cx + u * dx, cy - u * 0.72f, stroke)
            }
        }
        IncidentCategory.STALKING -> {
            // Walking figure
            canvas.drawCircle(cx + u * 0.12f, cy - u * 0.68f, u * 0.22f, fill)
            canvas.drawLine(cx + u * 0.06f, cy - u * 0.36f, cx - u * 0.06f, cy + u * 0.18f, stroke)
            canvas.drawLine(cx - u * 0.06f, cy + u * 0.18f, cx - u * 0.45f, cy + u * 0.78f, stroke)
            canvas.drawLine(cx - u * 0.06f, cy + u * 0.18f, cx + u * 0.38f, cy + u * 0.78f, stroke)
            canvas.drawLine(cx - u * 0.42f, cy - u * 0.02f, cx + u * 0.45f, cy - u * 0.16f, stroke)
        }
        IncidentCategory.TRANSIT_HAZARD -> drawTransitIcon(canvas, cx, cy, u, fill, stroke)
        IncidentCategory.POOR_LIGHTING -> {
            // Lightbulb with slash
            canvas.drawCircle(cx, cy - u * 0.18f, u * 0.48f, stroke)
            canvas.drawLine(cx - u * 0.22f, cy + u * 0.56f, cx + u * 0.22f, cy + u * 0.56f, stroke)
            canvas.drawLine(cx - u * 0.68f, cy - u * 0.68f, cx + u * 0.68f, cy + u * 0.68f, stroke)
        }
        IncidentCategory.DRINK_SPIKING -> {
            // Wine glass
            val cup = Path().apply {
                moveTo(cx - u * 0.58f, cy - u * 0.72f)
                lineTo(cx + u * 0.58f, cy - u * 0.72f)
                lineTo(cx, cy + u * 0.12f)
                close()
            }
            canvas.drawPath(cup, fill)
            canvas.drawLine(cx, cy + u * 0.08f, cx, cy + u * 0.74f, stroke)
            canvas.drawLine(cx - u * 0.40f, cy + u * 0.74f, cx + u * 0.40f, cy + u * 0.74f, stroke)
        }
        IncidentCategory.SUSPICIOUS_PRESENCE -> {
            // Group silhouette
            canvas.drawCircle(cx, cy - u * 0.34f, u * 0.26f, fill)
            canvas.drawArc(RectF(cx - u * 0.50f, cy + u * 0.02f, cx + u * 0.50f, cy + u * 0.85f), 180f, 180f, true, fill)
            canvas.drawCircle(cx - u * 0.56f, cy - u * 0.18f, u * 0.18f, fill)
            canvas.drawCircle(cx + u * 0.56f, cy - u * 0.18f, u * 0.18f, fill)
        }
        IncidentCategory.OTHER -> drawShieldPath(canvas, cx, cy, u * 0.90f, fill)
    }
}
