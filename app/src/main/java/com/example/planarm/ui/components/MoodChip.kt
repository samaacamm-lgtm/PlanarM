package com.example.planarm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.planarm.ui.theme.PlanarAccent
import com.example.planarm.ui.theme.PlanarBackground
import com.example.planarm.ui.theme.PlanarMTheme
import com.example.planarm.ui.theme.PlanarOnAccent
import com.example.planarm.ui.theme.PlanarTextPrimary

@Composable
fun MoodChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isSelected) {
        Box(
            modifier = modifier
                .height(48.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(PlanarAccent)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 22.dp)
                .semantics { contentDescription = "Kategori $label, dipilih" },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = PlanarOnAccent,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    } else {
        GlassSurface(
            modifier = modifier
                .height(48.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = "Kategori $label" },
            shape = RoundedCornerShape(999.dp),
            blurRadius = 16.dp,
            shadowElevation = 4.dp
        ) {
            Text(
                text = label,
                color = PlanarTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0C10)
@Composable
private fun MoodChipPreview() {
    PlanarMTheme(liquidGlassEnabled = false) {
        Row(
            modifier = Modifier
                .background(PlanarBackground)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MoodChip(label = "Semua", isSelected = true, onClick = {})
            MoodChip(label = "Santai", isSelected = false, onClick = {})
            MoodChip(label = "Fokus", isSelected = false, onClick = {})
        }
    }
}
