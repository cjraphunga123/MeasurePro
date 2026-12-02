package com.measurepro.app

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

private val Navy = Color(0xFF101B2D)
private val Panel = Color(0xFF1B2A40)
private val Mint = Color(0xFF50E3B1)

class MainActivity : ComponentActivity(), SensorEventListener {
    private lateinit var sensors: SensorManager
    private val pitch = mutableFloatStateOf(0f)
    private val roll = mutableFloatStateOf(0f)
    private val gravity = FloatArray(3)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sensors = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Mint, background = Navy, surface = Panel)) {
                MeasureProApp(pitch.floatValue, roll.floatValue)
            }
        }
    }
    override fun onResume() {
        super.onResume()
        sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }
    override fun onPause() { super.onPause(); sensors.unregisterListener(this) }
    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val a = 0.18f
        for (i in 0..2) gravity[i] = a * event.values[i] + (1f - a) * gravity[i]
        val x = gravity[0]; val y = gravity[1]; val z = gravity[2]
        roll.floatValue = Math.toDegrees(atan2(y.toDouble(), z.toDouble())).toFloat()
        pitch.floatValue = Math.toDegrees(atan2(-x.toDouble(), sqrt((y*y + z*z).toDouble()))).toFloat()
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

private enum class Page(val title: String) { LEVEL("Level"), PHOTO("Photo"), TOOLS("Tools"), HISTORY("History") }

@Composable
private fun MeasureProApp(pitch: Float, roll: Float) {
    var page by remember { mutableStateOf(Page.LEVEL) }
    var imperial by remember { mutableStateOf(false) }
    var known by remember { mutableStateOf("10") }
    var refPixels by remember { mutableStateOf("200") }
    var targetPixels by remember { mutableStateOf("350") }
    var history by remember { mutableStateOf(listOf<String>()) }
    val unit = if (imperial) "in" else "cm"
    val estimate = (known.toFloatOrNull() ?: 0f) * (targetPixels.toFloatOrNull() ?: 0f) /
        (refPixels.toFloatOrNull() ?: 1f).coerceAtLeast(1f)

    Scaffold(containerColor = Navy, topBar = {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text("MEASUREPRO", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text("Measure with confidence", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        }
    }, bottomBar = {
        NavigationBar(containerColor = Panel) {
            Page.entries.forEach { item ->
                NavigationBarItem(selected = page == item, onClick = { page = item },
                    icon = { Text(when(item) { Page.LEVEL -> "⊙"; Page.PHOTO -> "▣"; Page.TOOLS -> "∠"; Page.HISTORY -> "◷" }) },
                    label = { Text(item.title) })
            }
        }
    }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
            when (page) {
                Page.LEVEL -> {
                    Text("DIGITAL SPIRIT LEVEL", color = Mint, fontWeight = FontWeight.Bold)
                    Card(Modifier.fillMaxWidth().padding(top = 12.dp), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Live tilt", color = Color.LightGray)
                            Text("%.1f°".format(if (abs(roll) < abs(pitch)) roll else pitch), color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Bold)
                            BubbleLevel(pitch, roll)
                            val level = abs(pitch) < 0.5f && abs(roll) < 0.5f
                            Text(if (level) "LEVEL" else "ADJUST POSITION", color = if (level) Mint else Color(0xFFFFC66D), fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AngleCard("PITCH", pitch, Modifier.weight(1f))
                        AngleCard("ROLL", roll, Modifier.weight(1f))
                    }
                    Text("Place the phone flat for horizontal levelling or against an upright surface for vertical checks. Remove thick cases and calibrate against a known-flat surface.", color = Color.LightGray, modifier = Modifier.padding(top = 14.dp))
                }
                Page.PHOTO -> {
                    Text("CALIBRATED PHOTO MEASURE", color = Mint, fontWeight = FontWeight.Bold)
                    Text("Measure a known reference and target on the same plane. Enter their pixel spans from the photo to calculate an estimated length.", color = Color.LightGray, modifier = Modifier.padding(vertical = 12.dp))
                    OutlinedTextField(known, { known = it }, label = { Text("Known reference length ($unit)") }, singleLine = true)
                    OutlinedTextField(refPixels, { refPixels = it }, label = { Text("Reference span in pixels") }, singleLine = true)
                    OutlinedTextField(targetPixels, { targetPixels = it }, label = { Text("Target span in pixels") }, singleLine = true)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Imperial units", color = Color.White); Spacer(Modifier.weight(1f)); Switch(imperial, { imperial = it })
                    }
                    Text("Estimated target: %.2f %s".format(estimate, unit), color = Mint, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 12.dp))
                    Button(onClick = { history = listOf("Photo estimate: %.2f %s".format(estimate, unit)) + history }, modifier = Modifier.fillMaxWidth()) { Text("Save measurement") }
                    Text("Photo capture and on-image endpoint selection are next implementation steps. Perspective affects accuracy.", color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
                }
                Page.TOOLS -> {
                    Text("TOOLS & UNITS", color = Mint, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (imperial) "Imperial (in / ft)" else "Metric (mm / cm / m)", color = Color.White)
                        Spacer(Modifier.weight(1f)); Switch(imperial, { imperial = it })
                    }
                    Card(Modifier.fillMaxWidth().padding(top = 12.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Inclinometer", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("Pitch: %.2f°".format(pitch), color = Mint)
                            Text("Roll: %.2f°".format(roll), color = Mint)
                            Text("Pitch slope: %.1f%%".format(kotlin.math.tan(Math.toRadians(pitch.toDouble())) * 100), color = Color.LightGray)
                        }
                    }
                    Text("Room area, perimeter, angle conversion and AR depth-based measurement are scheduled next. AR requires a supported ARCore device.", color = Color.LightGray, modifier = Modifier.padding(top = 12.dp))
                }
                Page.HISTORY -> {
                    Text("MEASUREMENT HISTORY", color = Mint, fontWeight = FontWeight.Bold)
                    if (history.isEmpty()) Text("No saved measurements yet.", color = Color.LightGray, modifier = Modifier.padding(top = 16.dp))
                    history.forEach { entry ->
                        Card(Modifier.fillMaxWidth().padding(top = 8.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                            Text(entry, color = Color.White, modifier = Modifier.padding(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BubbleLevel(pitch: Float, roll: Float) {
    Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(205.dp)) {
            val c = center
            drawCircle(Color(0xFF52647A), radius = size.minDimension * 0.47f, style = Stroke(width = 5f))
            drawLine(Color(0xFF64748B), Offset(c.x, 0f), Offset(c.x, size.height), 2f)
            drawLine(Color(0xFF64748B), Offset(0f, c.y), Offset(size.width, c.y), 2f)
            val max = size.minDimension * 0.30f
            val dx = (roll / 25f).coerceIn(-1f, 1f) * max
            val dy = (pitch / 25f).coerceIn(-1f, 1f) * max
            drawCircle(Mint.copy(alpha = 0.2f), radius = 24.dp.toPx(), center = Offset(c.x + dx, c.y + dy))
            drawCircle(Mint, radius = 12.dp.toPx(), center = Offset(c.x + dx, c.y + dy))
        }
    }
}

@Composable
private fun AngleCard(label: String, value: Float, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(16.dp)) {
            Text(label, color = Color.LightGray, fontSize = 11.sp)
            Text("%.1f°".format(value), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
    }
}
