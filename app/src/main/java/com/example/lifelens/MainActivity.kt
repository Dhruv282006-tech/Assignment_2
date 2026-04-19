package com.example.lifelens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.*
import android.location.Geocoder
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import com.google.android.gms.location.*
import java.util.*

class MainActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var sensorManager: SensorManager
    private lateinit var textMotion: TextView
    private lateinit var textLocation: TextView
    private lateinit var videoView: VideoView

    private val IMAGE_REQ = 1
    private val VIDEO_REQ = 2

    private lateinit var locationCallback: LocationCallback

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val btnLocation = findViewById<Button>(R.id.btnLocation)
        val btnImage = findViewById<Button>(R.id.btnImage)
        val btnVideo = findViewById<Button>(R.id.btnVideo)

        textLocation = findViewById(R.id.textLocation)
        textMotion = findViewById(R.id.textMotion)
        val imageView = findViewById<ImageView>(R.id.imageView)
        videoView = findViewById(R.id.videoView)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager

        // Accelerometer check
        val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensor == null) {
            Toast.makeText(this, "Accelerometer not available", Toast.LENGTH_LONG).show()
        }

        // 📍 LOCATION BUTTON
        btnLocation.setOnClickListener {

            if (ActivityCompat.checkSelfPermission(
                    this,
                    Manifest.permission.ACCESS_FINE_LOCATION
                ) != PackageManager.PERMISSION_GRANTED
            ) {

                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                    1
                )

                Toast.makeText(this, "Permission required", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
            if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                Toast.makeText(this, "GPS is OFF", Toast.LENGTH_LONG).show()
            }

            startLocationUpdates()
        }

        // 🖼 IMAGE PICKER
        btnImage.setOnClickListener {
            val intent = Intent(
                Intent.ACTION_PICK,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            )
            startActivityForResult(intent, IMAGE_REQ)
        }

        // 🎥 VIDEO PICKER
        btnVideo.setOnClickListener {
            val intent = Intent(
                Intent.ACTION_PICK,
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            )
            startActivityForResult(intent, VIDEO_REQ)
        }
    }

    // 📍 REAL-TIME LOCATION + ADDRESS
    private fun startLocationUpdates() {

        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY, 3000
        ).build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {

                val location = result.lastLocation

                if (location != null) {

                    val geocoder = Geocoder(this@MainActivity, Locale.getDefault())

                    try {
                        val addresses = geocoder.getFromLocation(
                            location.latitude,
                            location.longitude,
                            1
                        )

                        if (!addresses.isNullOrEmpty()) {
                            val address = addresses[0]

                            val fullAddress =
                                "${address.locality}, ${address.adminArea}, ${address.countryName}"

                            textLocation.text =
                                "📍 $fullAddress\nLat: ${location.latitude}\nLng: ${location.longitude}"
                        }

                    } catch (e: Exception) {
                        textLocation.text =
                            "Lat: ${location.latitude}\nLng: ${location.longitude}"
                    }
                }
            }
        }

        fusedLocationClient.requestLocationUpdates(
            locationRequest,
            locationCallback,
            mainLooper
        )
    }

    // 📱 ACCELEROMETER (SMART)
    override fun onSensorChanged(event: SensorEvent?) {

        val x = event?.values?.get(0) ?: 0f
        val y = event?.values?.get(1) ?: 0f
        val z = event?.values?.get(2) ?: 0f

        val movement = Math.abs(x) + Math.abs(y)

        if (movement < 1.0) {
            textMotion.text = "📱 Device Stable (No significant movement)"
        } else {
            textMotion.text =
                "X (Left ↔ Right Tilt): $x\n" +
                        "Y (Up ↕ Down Tilt): $y\n" +
                        "Z (Gravity / Forward-Back): $z"
        }

        // Shake detection (bonus)
        if (Math.abs(x) > 8 || Math.abs(y) > 8 || Math.abs(z) > 15) {
            Toast.makeText(this, "📳 Shake Detected!", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    // 🔄 LIFECYCLE
    override fun onResume() {
        super.onResume()
        val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)

        if (::locationCallback.isInitialized) {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        }
    }

    // 📸 MEDIA HANDLING
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (resultCode == Activity.RESULT_OK) {
            val uri: Uri? = data?.data

            when (requestCode) {
                IMAGE_REQ -> {
                    findViewById<ImageView>(R.id.imageView).apply {
                        setImageURI(uri)
                        scaleType = ImageView.ScaleType.FIT_CENTER
                    }
                }

                VIDEO_REQ -> {
                    val mediaController = MediaController(this)
                    mediaController.setAnchorView(videoView)

                    videoView.setMediaController(mediaController)
                    videoView.setVideoURI(uri)
                    videoView.start()
                }
            }
        }
    }

    // 🔐 PERMISSION RESULT
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == 1 && grantResults.isNotEmpty()
            && grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(this, "Permission Granted", Toast.LENGTH_SHORT).show()
            startLocationUpdates()
        } else {
            Toast.makeText(this, "Permission Denied", Toast.LENGTH_SHORT).show()
        }
    }
}