package com.example.m9.plugins.sensor
import android.util.Log
import com.example.m9.plugins.*
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import com.example.m9.store.EventStore

class DeviceSensorPlugin @Inject constructor(private val store: EventStore) : Plugin {
  override val id = "device_sensor"
  override val types = setOf("steps")
  override suspend fun pull(type:String, sinceMs:Long, untilMs:Long): List<Event> {
    if (type != "steps" && type != "step_counter") return emptyList()
    val dayMs = TimeUnit.DAYS.toMillis(1)
    val start = sinceMs / dayMs
    val end = ((untilMs-1)/dayMs).coerceAtLeast(start)
    val out = mutableListOf<Event>()
    for (d in start..end) {
      val s = d*dayMs; val e = s+dayMs
      val value = 3500 + ((d % 3).toInt())*300
      out += Event("steps", s, e, value, "steps", source = id)
    }
    // EventStore에 동기화: 동일 범위/소스 데이터 정리 후 저장
    store.delete("steps", sinceMs, untilMs, source = id)
    Log.e("Test", "DeviceSensorPlugin.pull: store.write $out events")
    for (e in out) store.write(e)
    return out
  }
}
@Module @InstallIn(SingletonComponent::class) abstract class SensorBindings {
  @Binds @IntoSet abstract fun bind(p: DeviceSensorPlugin): Plugin
}
