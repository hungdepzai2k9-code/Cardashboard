package com.example.cardashboard

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.preference.PreferenceManager
import android.view.Gravity
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

class MainActivity : AppCompatActivity(), LocationListener {

    private lateinit var mapView: MapView
    private lateinit var speedTextView: TextView
    private lateinit var statusTextView: TextView
    private lateinit var songTitleTextView: TextView
    private lateinit var playPauseBtn: Button

    private var locationManager: LocationManager? = null
    private var carMarker: Marker? = null
    private var mediaPlayer: MediaPlayer? = null
    private var isPlaying = false

    private val pickAudioLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { playAudioFromUri(it) }
    }

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        startGpsTracking()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Configuration.getInstance().load(applicationContext, PreferenceManager.getDefaultSharedPreferences(applicationContext))
        Configuration.getInstance().userAgentValue = packageName

        val rootLayout = FrameLayout(this)

        mapView = MapView(this).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(17.0)
            controller.setCenter(GeoPoint(10.7769, 106.7009))
        }
        rootLayout.addView(mapView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))

        val topSpeedCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#CC111827"))
            setPadding(48, 20, 48, 20)
        }

        speedTextView = TextView(this).apply {
            text = "0"
            textSize = 48f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#38BDF8"))
            gravity = Gravity.CENTER
        }

        statusTextView = TextView(this).apply {
            text = "km/h • Đang tìm GPS..."
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        topSpeedCard.addView(speedTextView)
        topSpeedCard.addView(statusTextView)

        val topParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            topMargin = 24
        }
        rootLayout.addView(topSpeedCard, topParams)

        val bottomMusicBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#E60F172A"))
            setPadding(32, 20, 32, 20)
        }

        songTitleTextView = TextView(this).apply {
            text = "Chưa chọn bài nhạc"
            textSize = 16f
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val selectBtn = Button(this).apply {
            text = "Chọn nhạc"
            setOnClickListener { pickAudioLauncher.launch("audio/*") }
        }

        playPauseBtn = Button(this).apply {
            text = "Phát"
            setOnClickListener { togglePlayPause() }
        }

        bottomMusicBar.addView(songTitleTextView)
        bottomMusicBar.addView(selectBtn)
        bottomMusicBar.addView(playPauseBtn)

        val bottomParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.BOTTOM
        }
        rootLayout.addView(bottomMusicBar, bottomParams)

        setContentView(rootLayout)

        permissionLauncher.launch(arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ))
    }

    private fun startGpsTracking() {
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            locationManager?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 1f, this)
            statusTextView.text = "km/h • GPS sẵn sàng"
        }
    }

    override fun onLocationChanged(location: Location) {
        val speedKmh = (location.speed * 3.6).toInt()
        speedTextView.text = speedKmh.toString()
        statusTextView.text = "km/h • Tín hiệu GPS tốt"

        val currentPoint = GeoPoint(location.latitude, location.longitude)
        mapView.controller.animateTo(currentPoint)

        if (carMarker == null) {
            carMarker = Marker(mapView).apply {
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                title = "Vị trí xe"
            }
            mapView.overlays.add(carMarker)
        }
        carMarker?.position = currentPoint
        mapView.invalidate()
    }

    private fun playAudioFromUri(uri: Uri) {
        try {
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                setDataSource(applicationContext, uri)
                prepare()
                start()
            }
            isPlaying = true
            playPauseBtn.text = "Tạm dừng"
            songTitleTextView.text = "Đang phát: ${uri.lastPathSegment ?: "Nhạc của bạn"}"
        } catch (e: Exception) {
            Toast.makeText(this, "Không phát được file này", Toast.LENGTH_SHORT).show()
        }
    }

    private fun togglePlayPause() {
        mediaPlayer?.let {
            if (isPlaying) {
                it.pause()
                isPlaying = false
                playPauseBtn.text = "Tiếp tục"
            } else {
                it.start()
                isPlaying = true
                playPauseBtn.text = "Tạm dừng"
            }
        }
    }

    override fun onResume() {
        super.onResume()
        mapView.onResume()
    }

    override fun onPause() {
        super.onPause()
        mapView.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        locationManager?.removeUpdates(this)
        mediaPlayer?.release()
    }
}
