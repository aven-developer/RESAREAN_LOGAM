package com.scrapmetal.pro.presentation.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Map warna preset ke ARGB Long yang konsisten
val PRESET_COLORS = listOf(
    0xFF1F4E3DL to Color(0xFF1F4E3D), // Default ScrapMetal Green
    0xFFD32F2FL to Color(0xFFD32F2F), // Red
    0xFF1976D2L to Color(0xFF1976D2), // Blue
    0xFFFBC02DL to Color(0xFFFBC02D), // Yellow
    0xFF7B1FA2L to Color(0xFF7B1FA2), // Purple
    0xFFE64A19L to Color(0xFFE64A19), // DeepOrange
    0xFF00796BL to Color(0xFF00796B), // Teal
    0xFF455A64L to Color(0xFF455A64), // BlueGrey
    0xFFE91E63L to Color(0xFFE91E63), // Pink
    0xFF3F51B5L to Color(0xFF3F51B5), // Indigo
    0xFF03A9F4L to Color(0xFF03A9F4), // LightBlue
    0xFF00BCD4L to Color(0xFF00BCD4), // Cyan
    0xFF4CAF50L to Color(0xFF4CAF50), // Green
    0xFF8BC34AL to Color(0xFF8BC34A), // LightGreen
    0xFFCDDC39L to Color(0xFFCDDC39), // Lime
    0xFFFFC107L to Color(0xFFFFC107), // Amber
    0xFFFF9800L to Color(0xFFFF9800), // Orange
    0xFF795548L to Color(0xFF795548), // Brown
    0xFF9E9E9EL to Color(0xFF9E9E9E), // Grey
    0xFF39FF14L to Color(0xFF39FF14), // NeonGreen
    0xFFFF00FFL to Color(0xFFFF00FF), // NeonPink
    0xFFB39DDBL to Color(0xFFB39DDB), // PastelPurple
    0xFFF48FB1L to Color(0xFFF48FB1), // PastelPink
    0xFF90CAF9L to Color(0xFF90CAF9)  // PastelBlue
)

@Composable
fun ThemePickerView(
    initialColor: Long?,
    onColorSelected: (Long?) -> Unit,
    onSave: () -> Unit
) {
    // Cari Color object dari Long, atau null jika default
    var selectedArgb by remember(initialColor) { mutableStateOf(initialColor) }

    val displayColor = PRESET_COLORS.firstOrNull { it.first == selectedArgb }?.second
        ?: PRESET_COLORS[0].second

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "Pilih Tema Warna",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF333333),
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // Preset Colors Row (menggunakan Row biasa, bukan LazyRow)
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 20.dp)
        ) {
            PRESET_COLORS.forEach { (argbLong, color) ->
                val isSelected = selectedArgb == argbLong || (selectedArgb == null && argbLong == PRESET_COLORS[0].first)
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .then(
                            if (isSelected) Modifier.shadow(4.dp, CircleShape) else Modifier
                        )
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) Color.White else Color.LightGray,
                            shape = CircleShape
                        )
                        .clickable {
                            val newArgb = if (argbLong == PRESET_COLORS[0].first) null else argbLong
                            selectedArgb = newArgb
                            onColorSelected(newArgb)
                        }
                )
            }
        }

        // Preview Section
        val animatedColor by animateColorAsState(
            targetValue = displayColor,
            animationSpec = tween(400), label = "previewColor"
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                // Preview App Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(animatedColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Contoh App Bar", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Spacer(modifier = Modifier.height(10.dp))
                // Preview Button
                Button(
                    onClick = { /* preview saja */ },
                    colors = ButtonDefaults.buttonColors(containerColor = animatedColor),
                    modifier = Modifier.align(Alignment.End),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Text("Contoh Tombol", color = Color.White, fontSize = 12.sp)
                }
            }
        }

        // Tombol Aksi
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = {
                    selectedArgb = null
                    onColorSelected(null)
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Reset", fontSize = 13.sp)
            }
            Button(
                onClick = onSave,
                colors = ButtonDefaults.buttonColors(containerColor = animatedColor),
                modifier = Modifier.weight(1f)
            ) {
                Text("Simpan Tema", fontSize = 13.sp, color = Color.White)
            }
        }
    }
}
