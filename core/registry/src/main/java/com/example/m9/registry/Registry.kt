package com.example.m9.registry
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
@Serializable data class PluginsRegistry(
  val version:String, val plugins: Map<String, PluginSpec>, val priority: PrioritySpec,
  val allowlist: List<String> = emptyList(), val mergePolicy: MergePolicySpec? = null, val time: TimeSpec? = null
)
@Serializable data class PluginSpec(
  val enabled:Boolean = true,
  val types: List<String> = emptyList(),
  val permissions: List<String>? = null
)
@Serializable data class PrioritySpec(
  val default: List<String>,
  val overrides: Map<String, List<String>> = emptyMap()
)
@Serializable data class MergePolicySpec(
  val strategy:String = "prefer_first",
  val dedupeKey: List<String> = emptyList(),
  val overlapResolve:String = "max_value"
)
@Serializable data class TimeSpec(
  val timezone:String = "device",
  val dayBoundary:String = "00:00"
)
object PluginsRegistryLoader {
  private val json = Json { ignoreUnknownKeys = true }
  fun parse(text:String): PluginsRegistry = json.decodeFromString(PluginsRegistry.serializer(), text)
}
