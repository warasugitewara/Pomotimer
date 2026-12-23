package com.example.pomodoro.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pomodoro.BuildConfig
import com.example.pomodoro.R

private const val APACHE_2 = "Apache License 2.0"

@Composable
internal fun AboutSection() {
    SectionHeader("情報")
    InfoRow(R.drawable.ic_info, "バージョン", BuildConfig.VERSION_NAME)
    InfoRow(R.drawable.ic_code, "開発情報", "Jetpack Compose + Material3")

    Spacer(Modifier.height(16.dp))

    SectionHeader("クレジット")
    LinkRow(R.drawable.ic_code, "Repository", "GitHub - Pomotimer", "https://github.com/warasugitewara/Pomotimer")
    LinkRow(R.drawable.ic_person, "Developer", ".warasugi", "https://github.com/warasugitewara")
    LinkRow(R.drawable.ic_gavel, "License", "MIT License", "https://github.com/warasugitewara/Pomotimer/blob/main/LICENSE")

    Spacer(Modifier.height(16.dp))

    SectionHeader("OSS Credits")
    InfoRow(R.drawable.ic_storage, "Room", APACHE_2)
    InfoRow(R.drawable.ic_save, "DataStore", APACHE_2)
    InfoRow(R.drawable.ic_swap_horiz, "Navigation 3", APACHE_2)
    InfoRow(R.drawable.ic_palette, "Material Symbols", APACHE_2)
    InfoRow(R.drawable.ic_text_fields, "JetBrains Mono", "SIL Open Font License 1.1")

    Spacer(Modifier.height(32.dp))

    Text(
        "Pomotimer for Creators",
        modifier = Modifier.fillMaxWidth().alpha(0.5f),
        textAlign = TextAlign.Center,
        fontSize = 12.sp
    )
}
