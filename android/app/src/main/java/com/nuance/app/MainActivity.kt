package com.nuance.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nuance.app.ui.theme.NuanceTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NuanceTheme {
                NuanceRootScreen()
            }
        }
    }
}

@Composable
private fun NuanceRootScreen() {
    var selectedTab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    val items = listOf(
        "Tra cứu" to Icons.Outlined.Search,
        "Ôn tập" to Icons.Outlined.Style,
        "Kho từ" to Icons.Outlined.Book,
        "Cài đặt" to Icons.Outlined.Settings,
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                items.forEachIndexed { index, (label, icon) ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) },
                    )
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (selectedTab) {
                0 -> {
                    Text("Nuance", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "Tra cách diễn đạt tự nhiên theo ngữ cảnh — không dịch máy từng từ.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Ví dụ: sự tiện lợi trong tiếng anh là gì…") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                    )
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("hassle-free", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "/ˈhæs.əl friː/ · adj · Tự nhiên / Gọn nhẹ",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "Thẻ mẫu — kết nối Cloudflare Workers backend để tra cứu trực tiếp bằng Gemini / Claude Haiku.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }

                1 -> {
                    Text("Ôn tập FSRS", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "Tối đa 15 thẻ/ngày · Offline-first với Room · Nhắc ôn nhẹ nhàng lúc 07:00 AM.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                2 -> {
                    Text("Kho từ đã lưu", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "Lưu 1 chạm — AI tự gắn tag #Work, #Casual, #Idiom…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                else -> {
                    Text("Cài đặt", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "Giờ nhắc ôn mặc định: 07:00 AM (tùy chỉnh trong bản v1) · Personal Bearer Token lưu trong Android Keystore.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
