package ph.edu.ciit.shuttletracker.ui.components

import android.graphics.Color as AColor
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import ph.edu.ciit.shuttletracker.ShuttleApp
import ph.edu.ciit.shuttletracker.domain.RouteGeo
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.domain.TowerGeo
import ph.edu.ciit.shuttletracker.ui.figma.DESIGN_W
import ph.edu.ciit.shuttletracker.ui.figma.figma
import ph.edu.ciit.shuttletracker.ui.theme.Brand
import java.io.File

private fun TowerGeo.P.gp() = GeoPoint(lat, lng)

/** Free OpenStreetMap map (no API key, no billing). Same slot as the drawn / Google map. */
@Composable
fun OsmCampusMap(
    modifier: Modifier,
    from: Tower,
    shuttleProgress: Float?,
    mapHeight: Float,
    shuttlePos: TowerGeo.P?,
) {
    val ctx = LocalContext.current
    val hasLoc = (ctx.applicationContext as ShuttleApp).graph.location.hasPermission()
    val a = TowerGeo.interweave
    val b = TowerGeo.glitch

    val shuttle: GeoPoint? = when {
        shuttleProgress == null -> null
        shuttlePos != null -> shuttlePos.gp()
        else -> RouteGeo.pointAt(RouteGeo.path(from, from.other), shuttleProgress.toDouble()).gp()
    }

    val mapView = remember {
        val cfg = Configuration.getInstance()
        cfg.userAgentValue = ctx.packageName
        cfg.osmdroidBasePath = File(ctx.cacheDir, "osmdroid")
        cfg.osmdroidTileCache = File(ctx.cacheDir, "osmdroid/tiles")
        MapView(ctx).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(17.0)
            controller.setCenter(GeoPoint((a.lat + b.lat) / 2, (a.lng + b.lng) / 2))
            overlays.add(Polyline().apply {
                setPoints(RouteGeo.path(Tower.INTERWEAVE, Tower.GLITCH).map { it.gp() })
                outlinePaint.color = Brand.Cyan.toArgb()
                outlinePaint.strokeWidth = 14f
            })
            overlays.add(Marker(this).apply { position = a.gp(); title = "Interweave Tower"; setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM) })
            overlays.add(Marker(this).apply { position = b.gp(); title = "Glitch Tower"; setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM) })
        }
    }
    val shuttleMarker = remember {
        Marker(mapView).apply {
            title = "Shuttle"
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            icon = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Brand.Navy.toArgb())
                setStroke(5, AColor.WHITE)
                setSize(44, 44)
            }
        }
    }

    val myLocation = remember { arrayOfNulls<MyLocationNewOverlay>(1) }
    DisposableEffect(Unit) {
        mapView.onResume()
        onDispose {
            myLocation[0]?.disableMyLocation() // stop GPS when the map leaves the screen
            mapView.onPause(); mapView.onDetach()
        }
    }

    Box(modifier.figma(0f, 0f, DESIGN_W, mapHeight)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { mapView },
            update = { mv ->
                if (mv.tag == null && hasLoc) {
                    val me = MyLocationNewOverlay(GpsMyLocationProvider(ctx), mv)
                    me.enableMyLocation()
                    myLocation[0] = me
                    mv.overlays.add(me)
                    mv.tag = "me"
                }
                if (shuttle != null) {
                    shuttleMarker.position = shuttle
                    if (!mv.overlays.contains(shuttleMarker)) mv.overlays.add(shuttleMarker)
                } else {
                    mv.overlays.remove(shuttleMarker)
                }
                mv.invalidate()
            },
        )
    }
}
