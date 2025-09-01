package com.example.m9
import androidx.compose.runtime.Composable
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.jsonPrimitive
import com.example.m9.Blocks.registerBlocks
import com.example.m9.Blocks.LocalNavController
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.compose.runtime.CompositionLocalProvider
import com.example.m9.Blocks.TrackerDetailScreen

/**
 * 앱 루트 컴포저블.
 * - registerBlocks: UI 블록 렌더러 등록
 * - NavHost: home / tracker_detail/{type} 화면 전환
 * - PullToRefreshBox: home에서 당겨서 새로고침 시 UiViewModel.refreshNow() 호출
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun App(manifest: ProjectUi, repos: Repos) {
  val vm = androidx.compose.runtime.remember { UiViewModel() }
  var registered by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

  androidx.compose.runtime.LaunchedEffect(Unit) {
    registerBlocks()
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
  MaterialTheme {
    if (registered) {
      val navController = rememberNavController()
      CompositionLocalProvider(LocalNavController provides navController) {
        NavHost(navController = navController, startDestination = "home") {
          composable("home") {
            var refreshing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            val pState = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
            val screens = manifest.screens
            var selectedTab by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0) }
            androidx.compose.material3.pulltorefresh.PullToRefreshBox(
              isRefreshing = refreshing,
              onRefresh = {
                refreshing = true
                vm.refreshNow()
                refreshing = false
              },
              state = pState
            ) {
              Scaffold(
                bottomBar = {
                  NavigationBar {
                    screens.forEachIndexed { index, screen ->
                      NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        label = { Text(screen.title.ifEmpty { screen.id }) },
                        icon = { Spacer(Modifier.size(0.dp)) }
                      )
                    }
                  }
                }
              ) { innerPadding ->
                Column(Modifier.fillMaxSize().padding(innerPadding)) {
                  val current = screens.getOrNull(selectedTab) ?: screens.first()
                  RenderScreen(current, vm, repos)
                }
              }
            }
          }
          composable("tracker_detail/{type}") { backStackEntry ->
            val type = backStackEntry.arguments?.getString("type") ?: ""
            TrackerDetailScreen(type = type, repos = repos, vm = vm, onBack = { navController.popBackStack() })
          }
        }
      }
    }
  }
}

// DebugBar는 필요 시 주석 해제하여 사용
// @Composable private fun DebugBar(repos: Repos) { /* ...existing code... */ }
