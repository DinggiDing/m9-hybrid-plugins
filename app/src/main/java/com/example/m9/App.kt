package com.example.m9
import androidx.compose.runtime.Composable
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.jsonPrimitive
import androidx.compose.runtime.rememberCoroutineScope
import android.util.Log
import kotlinx.coroutines.launch

/**
 * 앱 루트 컴포저블.
 * - registerBlocks: UI 블록 렌더러 등록
 * - PullToRefreshBox: 당겨서 새로고침 시 UiViewModel.refreshNow() 호출
 * - DebugBar: EventStore 전체 덤프 버튼 제공
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun App(manifest: ProjectUi, repos: Repos) {
  val vm = androidx.compose.runtime.remember { UiViewModel() }
  var registered by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

  androidx.compose.runtime.LaunchedEffect(Unit) {
    // 블록 렌더러 등록 일괄 처리
    registerBlocks()
    // Panel은 이곳에서 조립
    Registry.register("Panel") { n, v, r ->
      Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
          Text(n.props?.get("title")?.jsonPrimitive?.content ?: "Panel", style = MaterialTheme.typography.titleMedium)
          Spacer(Modifier.height(8.dp))
          n.children?.forEach { child -> Registry.get(child.type)?.invoke(child, v, r) }
        }
      }
    }
    registered = true
  }
  val first = manifest.screens.first()
  MaterialTheme {
    if (registered) {
      var refreshing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
      val pState = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
      androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
          refreshing = true
          vm.refreshNow()
          refreshing = false
        },
        state = pState
      ) {
        Column(Modifier.fillMaxSize()) {
          DebugBar(repos)
          RenderScreen(first, vm, repos)
        }
      }
    }
  }
}

/**
 * 상단 디버그 바.
 * - Dump Events 버튼: EventStore.all()을 호출하고 최대 100개까지 로그로 출력
 */
@Composable private fun DebugBar(repos: Repos) {
  val scope = rememberCoroutineScope()
  Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
      TextButton(onClick = {
        scope.launch {
          val all = repos.eventStore.all()
          Log.d("EventStore", "all(): count=" + all.size)
          // 과도한 로그 방지를 위해 최대 100개만 출력
          all.take(100).forEachIndexed { idx, e ->
            Log.d("EventStore", "#" + idx + ": type=" + e.type + ", src=" + e.source + ", start=" + e.startMs + ", end=" + e.endMs + ", value=" + e.valueNum + ", unit=" + e.unit)
          }
          if (all.size > 100) Log.d("EventStore", "... truncated " + (all.size - 100) + " more events")
        }
      }) { Text("Dump Events") }
    }
  }
}
