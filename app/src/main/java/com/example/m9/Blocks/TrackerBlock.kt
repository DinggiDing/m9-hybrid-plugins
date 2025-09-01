package com.example.m9.Blocks

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.m9.Node
import com.example.m9.Repos
import com.example.m9.UiViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import java.time.ZoneId
import kotlin.collections.chunked
import kotlin.collections.forEach

/**
 * Trackers 블록 (Navigation 사용)
 * - 카드 클릭 시 NavHost의 tracker_detail/{type}로 네비게이션
 */
@Composable fun TrackersBlock(node: Node, vm: UiViewModel, repos: Repos) {
    val nav = LocalNavController.current
    Surface(tonalElevation=2.dp, modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = "Trackers",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
            )
            val dataTypes = remember(node) {
                node.props?.get("types")?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }?.distinct()
                    ?: listOf("steps", "sleep", "activity")
            }
            val chunkedTypes = dataTypes.chunked(2)
            chunkedTypes.forEach { rowTypes ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    rowTypes.forEach { type ->
                        TrackerCard(
                            type = type,
                            modifier = Modifier.weight(1f),
                            repos = repos, vm = vm
                        ) {
                            nav?.navigate("tracker_detail/$type")
                        }
                    }
                    if (rowTypes.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

/**
 * Tracker 단일 카드
 * - 좌상단 24dp 라운드 배경 + 단색 아이콘(Material Icons)
 * - 본문: 1줄 제목(semibold, #2A3B47) + 2줄 값(굵게, #0E3A5C)
 * - 값은 DefaultMetricsRepo를 통해 today 기준 우선순위 단일 값으로 로드
 */
@Composable
private fun TrackerCard(
    type: String,
    modifier: Modifier = Modifier,
    repos: Repos,
    vm: UiViewModel,
    onClick: () -> Unit
) {
    var value by remember { mutableStateOf<Number?>(null) }
    val refresh by vm.refresh.collectAsState()
    // 우선순위 정책에 따른 단일 today 값 로드
    LaunchedEffect(type, refresh) {
        try {
            val result = repos.metrics.get("$type.sum", "today")
            value = result
        } catch (e: Exception) {
            Log.w("TrackerCard", "Failed to load $type data: ${e.message}")
            value = 0
        }
    }
    Card(
        modifier = modifier.fillMaxWidth().height(120.dp).clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier.size(24.dp).background(color = getTypeColor(type),
                    shape = RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = getTypeIcon(type),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column {
                Text(
                    text = getTypeName(type),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, color = Color(0xFF2A3B47))
                )
                Text(
                    text = formatValue(type, value),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, color = Color(0xFF0E3A5C))
                )
            }
        }
    }
}

/**
 * Tracker 상세 시계열 뷰
 * - 뒤로가기(App bar 수준 간단 UI)
 * - DefaultSeriesRepo로 최근 7일(day) 데이터 로드 및 리스트 표시
 */
@Composable
private fun TrackerDetailView(
    type: String,
    onBack: () -> Unit,
    repos: Repos,
    vm: UiViewModel
) {
    var seriesData by remember { mutableStateOf<List<Pair<String, Number>>>(emptyList()) }
    val refresh by vm.refresh.collectAsState()
    var showManual by remember { mutableStateOf(false) }
    // 최근 7일간 일 단위 시계열 로드
    LaunchedEffect(type, refresh) {
        try {
            val result = repos.series.get("$type.daily", "7d", "day")
            seriesData = result
        } catch (e: Exception) {
            Log.w("TrackerDetail", "Failed to load $type series data: ${e.message}")
            seriesData = emptyList()
        }
    }
    Surface(tonalElevation=2.dp, modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로가기")
                }
                Text(
                    text = "${getTypeName(type)} Details",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 8.dp)
                )
                Spacer(modifier = Modifier.weight(1f))
                if (repos.pluginIds.contains("manual")) {
                    Button(onClick = { showManual = true }) { Text("수동 입력") }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            if (seriesData.isEmpty()) {
                Text("데이터 로딩 중...")
            } else {
                Text(text = "지난 7일간 데이터", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 12.dp))
                seriesData.forEach { (date, value) ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = date, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = formatValue(type, value),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = Color(0xFF0E3A5C))
                            )
                        }
                    }
                }
            }
        }
    }
    if (showManual) ManualInputDialog(typeId = type, onDismiss = { showManual = false }, repos = repos, vm = vm)
}

// 수동 입력 다이얼로그: 오늘 날짜 기준 자동 수집값 요약 + 값 입력/저장
@Composable
private fun ManualInputDialog(typeId: String, onDismiss: () -> Unit, repos: Repos, vm: UiViewModel) {
    val now = remember { System.currentTimeMillis() }
    val dayMs = 24L * 60 * 60 * 1000
    val start = (now / dayMs) * dayMs
    val end = start + dayMs
    var value by remember { mutableStateOf(0) }
    var overrideExisting by remember { mutableStateOf(true) }
    var breakdown by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }
    val unit = remember(typeId) { when (typeId) { "steps" -> "steps"; "sleep" -> "min"; "activity" -> "min"; else -> "count" } }
    LaunchedEffect(typeId, start, end) {
        breakdown = repos.breakdown.breakdown(typeId, start, end, excludeSources = setOf("manual"))
    }
    val dateStr = remember(start) {
        Instant.ofEpochMilli(start).atZone(ZoneId.systemDefault()).toLocalDate().toString()
    }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("수동 입력 - ${getTypeName(typeId)}") },
        text = {
            Column {
                Text("오늘($dateStr) 자동 수집값")
                if (breakdown.isEmpty()) Text("데이터 없음") else breakdown.forEach { (src, sum) -> Text("- $src: $sum") }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = if (value == 0) "" else value.toString(),
                    onValueChange = { v -> value = v.toIntOrNull() ?: 0 },
                    label = { Text("값 ($unit)") }
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = overrideExisting, onCheckedChange = { overrideExisting = it })
                    Text("기존 수동값 덮어쓰기")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val s = System.currentTimeMillis()
                val e = s + 1L
                val v = value; val o = overrideExisting
                val tag = "Manual"
                val scopeLocal = scope
                scopeLocal.launch {
                    try {
                        repos.manual.saveManual(typeId, v, s, e, unit, o)
                        Log.d(tag, "save success typeId=$typeId, value=$v")
                        vm.refreshNow()
                    } catch (t: Throwable) {
                        Log.e(tag, "save failed typeId=$typeId, error=${t.message}", t)
                    }
                }
                onDismiss()
            }) { Text("저장") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
    )
}

/** Material Icons 매핑: 타입별 대표 아이콘 선택 */
private fun getTypeIcon(type: String): ImageVector {
    return when (type) {
        "steps" -> Icons.Default.Star
        "sleep" -> Icons.Default.Share
        "activity" -> Icons.Default.AccountCircle
        else -> Icons.Default.AddCircle
    }
}

/** 타입별 단색 배경 색상 */
private fun getTypeColor(type: String): Color {
    return when (type) {
        "steps" -> Color(0xFF4CAF50)
        "sleep" -> Color(0xFF9C27B0)
        "activity" -> Color(0xFFFF9800)
        else -> Color(0xFF2196F3)
    }
}

/** 타입 표시명 */
private fun getTypeName(type: String): String {
    return when (type) {
        "steps" -> "Steps"
        "sleep" -> "Sleep"
        "activity" -> "Activity"
        else -> type.replaceFirstChar { it.uppercase() }
    }
}

/** 값 표기 포맷(단위/콤마/시:분) */
private fun formatValue(type: String, value: Number?): String {
    if (value == null) return "..."
    return when (type) {
        "steps" -> {
            val steps = value.toInt()
            "${steps.toString().replace(Regex("(?<=\\d)(?=(\\d{3})+(?!\\d))"), ",")} steps"
        }
        "sleep" -> {
            val minutes = value.toInt()
            val hours = minutes / 60
            val remainingMinutes = minutes % 60
            "${hours}h ${remainingMinutes}m"
        }
        "activity" -> "${value.toInt()} min"
        else -> value.toString()
    }
}

/** 외부에서 사용할 상세 화면 Wrapper (NavHost에서 사용) */
@Composable
fun TrackerDetailScreen(type: String, repos: Repos, vm: UiViewModel, onBack: () -> Unit) {
    TrackerDetailView(type = type, onBack = onBack, repos = repos, vm = vm)
}
