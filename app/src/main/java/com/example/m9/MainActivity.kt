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
      eventStore = eventStore
    )
    setContent { App(manifest, repos) }
  }
}
