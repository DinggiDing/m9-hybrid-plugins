package com.example.m9
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import com.example.m9.plugins.Plugin
import com.example.m9.registry.PluginsRegistryLoader
import com.example.m9.repo.DefaultMetricsRepo
import com.example.m9.repo.DefaultSeriesRepo
import com.example.m9.repo.DefaultBreakdownRepo
import com.example.m9.store.ManualWriteRepo
import java.util.ServiceLoader
import com.example.m9.store.EventStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.Instant
import java.time.temporal.ChronoUnit

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
  @Inject lateinit var corePlugins: Set<@JvmSuppressWildcards Plugin>
  @Inject lateinit var manual: ManualWriteRepo
  @Inject lateinit var eventStore: EventStore

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val uiJson = assets.open("manifests/projects/nursing-150/project-ui.json").bufferedReader().use { it.readText() }
    val registryText = assets.open("manifests/plugins/registry.json").bufferedReader().use { it.readText() }
    val manifest = ManifestLoader.loadProjectUi(uiJson)
    val reg = PluginsRegistryLoader.parse(registryText)
    val external = ServiceLoader.load(Plugin::class.java).toList()
    val combined = (corePlugins + external).distinctBy { it.id }.filter { reg.allowlist.isEmpty() || it.id in reg.allowlist }
    // order (default first), others append
    val byId = combined.associateBy { it.id }
    val ordered = (reg.priority.default + combined.map { it.id }).distinct().mapNotNull { byId[it] }

    val repos = Repos(
      metrics = DefaultMetricsRepo(ordered, reg.priority, eventStore),
      series = DefaultSeriesRepo(ordered, reg.priority, eventStore),
      breakdown = DefaultBreakdownRepo(eventStore),
      manual = manual,
      eventStore = eventStore,
      pluginIds = ordered.map { it.id }.toSet()
    )

    // 플러그인 데이터 초기화
    initializePluginData(ordered)

    setContent { App(manifest, repos) }
  }

  /**
   * 앱 시작 시 플러그인들에서 최근 데이터를 pull해서 EventStore에 저장
   */
  private fun initializePluginData(plugins: List<Plugin>) {
    CoroutineScope(Dispatchers.IO).launch {
      try {
        Log.d("MainActivity", "Starting plugin data initialization...")

        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).truncatedTo(ChronoUnit.DAYS)
        val weekAgo = today.minusDays(7)

        val since = weekAgo.toInstant().toEpochMilli()
        val until = today.plusDays(1).toInstant().toEpochMilli()

        // 주요 데이터 타입들
        val dataTypes = listOf("steps", "calories", "distance", "sleep", "heart_rate", "weight")

        for (plugin in plugins) {
          if (plugin.id == "manual") continue // manual 플러그인은 스킵

          Log.d("MainActivity", "Initializing data from plugin: ${plugin.id}")

          for (type in dataTypes) {
            try {
              val events = plugin.pull(type, since, until)
              if (events.isNotEmpty()) {
                Log.d("MainActivity", "Pulled ${events.size} $type events from ${plugin.id}")

                // 기존 데이터 삭제 후 새 데이터 저장
                eventStore.delete(type, since, until, source = plugin.id)
                for (event in events) {
                  eventStore.write(event)
                }

                Log.d("MainActivity", "Saved ${events.size} $type events from ${plugin.id} to EventStore")
              }
            } catch (e: Exception) {
              Log.w("MainActivity", "Failed to pull $type data from ${plugin.id}: ${e.message}")
            }
          }
        }

        Log.d("MainActivity", "Plugin data initialization completed")

      } catch (e: Exception) {
        Log.e("MainActivity", "Error during plugin data initialization", e)
      }
    }
  }
}
