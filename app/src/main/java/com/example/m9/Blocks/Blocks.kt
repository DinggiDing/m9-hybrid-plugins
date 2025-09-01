package com.example.m9.Blocks
// Trackers, Metrics, Series 등 앱 홈 섹션을 구성하는 Compose 블록 모음.
// - Trackers: types 별 카드(2열 그리드) + 우선순위 단일 값 + 상세 시계열 뷰
// - Metrics: 단일 KPI 값 표출
// - SeriesChart: 간단한 시계열 표출 샘플
// - DataGate/Survey/Nudge: 예시 블록
import android.util.Log
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.*
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import com.example.m9.Node
import com.example.m9.Registry
import com.example.m9.Repos
import com.example.m9.UiViewModel
import java.time.Instant
import java.time.ZoneId
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavController

// NavController를 Blocks에 주입하기 위한 CompositionLocal
val LocalNavController = staticCompositionLocalOf<NavController?> { null }

@Suppress("UNUSED_PARAMETER")
@Composable fun DataGateBlock(node: Node, vm: UiViewModel) {
  Surface(tonalElevation=2.dp, modifier=Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp)) {
      Text("권한/연결", style = MaterialTheme.typography.titleMedium)
      Text(
        "필요 타입: " + (node.props?.get("types")?.jsonArray?.joinToString {
          it.jsonPrimitive.content } ?: "n/a")
      )
      Button(onClick={ }, modifier=Modifier.padding(top=8.dp)){
        Text("권한 요청")
      }
    }
  }
}
@Composable fun MetricsBlock(node: Node, vm: UiViewModel, repos: Repos) {
  Surface(tonalElevation=2.dp, modifier=Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp)) {
      Text("KPI", style = MaterialTheme.typography.titleMedium)
      val arr = node.query?.jsonArray ?: return@Column
      val first = arr.first().jsonObject
      val metric = first["metric"]!!.jsonPrimitive.content
      val range  = first["range"]!!.jsonPrimitive.content
      Log.e("Metrics", "Rendering metric=$metric, range=$range")
      var value by remember { mutableStateOf<Number?>(null) }
      val refresh by vm.refresh.collectAsState()
      LaunchedEffect(metric, range, refresh) {
        // 값 로드 시점 로깅
        Log.d("Metrics", "fetching metric=" + metric + ", range=" + range + ", refreshTick")
        val result = repos.metrics.get(metric, range)
        Log.d("Metrics", "loaded metric=" + metric + ", range=" + range + ", value=" + result)
        value = result
      }
      Text("$metric ($range) = ${value ?: "..."}")
      ActionsRow(node, vm, repos)
    }
  }
}
@Composable fun SeriesChartBlock(node: Node, vm: UiViewModel, repos: Repos) {
  Surface(tonalElevation=2.dp, modifier=Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp)) {
      Text("Chart", style = MaterialTheme.typography.titleMedium)
      val q = node.query!!.jsonObject
      val series = q["series"]!!.jsonPrimitive.content
      val range  = q["range"]!!.jsonPrimitive.content
      val groupBy = q["groupBy"]!!.jsonPrimitive.content
      var pts by remember { mutableStateOf<List<Pair<String, Number>>>(emptyList()) }
      val refresh by vm.refresh.collectAsState()
      LaunchedEffect(series, range, groupBy, refresh) {
        pts = repos.series.get(series, range, groupBy)
      }
      for ((x,y) in pts) Text("$x : $y")
    }
  }
}
@Suppress("UNUSED_PARAMETER")
@Composable fun SurveyFormBlock(node: Node, vm: UiViewModel) {
  Surface(tonalElevation=2.dp, modifier=Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp)) {
      Text("설문", style=MaterialTheme.typography.titleMedium)
      Text("스키마: "+node.props?.get("schemaRef")?.jsonPrimitive?.content)
      Button(onClick={ }, modifier=Modifier.padding(top=8.dp)){
        Text("제출")
      }
    }
  }
}
@Composable fun NudgeBlock(node: Node) {
  Surface(tonalElevation=2.dp, modifier=Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp)) {
      Text("알림", style=MaterialTheme.typography.titleMedium)
      Text("템플릿: "+node.props?.get("template")?.jsonPrimitive?.content)
    }
  }
}

@Composable private fun ActionsRow(node: Node, vm: UiViewModel, repos: Repos) {
  val actions = node.actions ?: return
  val arr = actions.jsonArrayOrNull() ?: return
  Row(Modifier.padding(top=8.dp)) {
    arr.forEach { act ->
      val obj = act.jsonObject
      val type = obj["type"]?.jsonPrimitive?.content ?: return@forEach
      if (type == "manual.openEditor") {
        val label = obj["label"]?.jsonPrimitive?.content ?: "수동 입력"
        val typeId = obj["typeId"]?.jsonPrimitive?.content ?: return@forEach
        ManualOpenButton(label, typeId, repos, vm)
        Spacer(Modifier.width(8.dp))
      }
    }
  }
}

@Composable private fun ManualOpenButton(label:String, typeId:String, repos: Repos, vm: UiViewModel) {
  var show by remember { mutableStateOf(false) }
  Button(onClick = {
    Log.d("Manual", "open editor label=" + label + ", typeId=" + typeId)
    show = true
  }) {
    Text(label)
  }
  if (show) ManualEditorDialog(typeId = typeId, onDismiss = { show = false }, repos = repos, vm = vm)
}

@Composable private fun ManualEditorDialog(typeId:String, onDismiss:()->Unit, repos: Repos, vm: UiViewModel) {
  val now = remember { System.currentTimeMillis() }
  val dayMs = 24L*60*60*1000
  val start = (now / dayMs) * dayMs
  val end = start + dayMs
  var value by remember { mutableStateOf(0) }
  var overrideExisting by remember { mutableStateOf(true) }
  var breakdown by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }
  val unit = remember(typeId) { when(typeId){ "steps"->"steps"; "sleep"->"min"; else->"count" } }
  LaunchedEffect(typeId, start, end) {
    breakdown = repos.breakdown.breakdown(typeId, start, end, excludeSources = setOf("manual"))
  }
  val dateStr = remember(start) {
    Instant.ofEpochMilli(start).atZone(ZoneId.systemDefault()).toLocalDate().toString()
  }
  val scope = rememberCoroutineScope()
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("수동 입력 - $typeId") },
    text = {
      Column {
        Text("오늘($dateStr) 자동 수집값")
        if (breakdown.isEmpty()) Text("데이터 없음") else breakdown.forEach { (src, sum) -> Text("- $src: $sum") }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
          value = if (value==0) "" else value.toString(),
          onValueChange={ v-> value = v.toIntOrNull() ?: 0 },
          label={
            Text("값 (${unit})")
          }
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(checked = overrideExisting, onCheckedChange = { overrideExisting = it })
          Text("기존 수동값 덮어쓰기")
        }
      }
    },
    confirmButton = {
      Button(onClick = {
        val nowSave = System.currentTimeMillis()
        val s = nowSave
        val e = nowSave + 1L
        val v = value; val o = overrideExisting
        Log.d("Manual", "save request typeId=" + typeId + ", value=" + v + ", start=" + s + ", end=" + e + ", unit=" + unit + ", override=" + o)
        val tag = "Manual"
        val scopeLocal = scope
        scopeLocal.launch {
          try {
            repos.manual.saveManual(typeId, v, s, e, unit, o)
            Log.d(tag, "save success typeId=" + typeId + ", value=" + v)
            vm.refreshNow()
          }
          catch (t: Throwable) { Log.e(tag, "save failed typeId=" + typeId + ", error=" + t.message, t) }
        }
        onDismiss()
      }) {
        Text("저장")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
  )
}



private fun JsonElement.jsonArrayOrNull(): JsonArray? = try { this.jsonArray } catch (_:Throwable){ null }

fun registerBlocks() {
  Registry.register("DataGate") { n, v, _ -> DataGateBlock(n, v) }
  Registry.register("Metrics") { n, v, r -> MetricsBlock(n, v, r) }
  Registry.register("SeriesChart") { n, v, r -> SeriesChartBlock(n, v, r) }
  Registry.register("SurveyForm") { n, v, _ -> SurveyFormBlock(n, v) }
  Registry.register("Nudge") { n, _, _ -> NudgeBlock(n) }
  Registry.register("Trackers") { n, v, r -> TrackersBlock(n, v, r) }
}
