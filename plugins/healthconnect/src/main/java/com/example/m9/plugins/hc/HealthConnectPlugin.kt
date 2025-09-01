package com.example.m9.plugins.hc
import com.example.m9.plugins.*
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import com.example.m9.store.EventStore

class HealthConnectPlugin @Inject constructor(private val store: EventStore) : Plugin {
  override val id = "health_connect"
  override val types = setOf("steps","sleep","activity")
  override suspend fun pull(type:String, sinceMs:Long, untilMs:Long): List<Event> {
    if (type != "steps") return emptyList()
    val dayMs = TimeUnit.DAYS.toMillis(1)
    val start = sinceMs / dayMs
    val end = ((untilMs-1)/dayMs).coerceAtLeast(start)
    val out = mutableListOf<Event>()
    for (d in start..end) {
      val s = d*dayMs; val e = s+dayMs
      val value = 7000 + ((d % 4).toInt())*800
      out += Event("steps", s, e, value, "steps", source = id)
    }
    // EventStore에 동기화: 동일 범위/소스 데이터 정리 후 저장
    store.delete(type, sinceMs, untilMs, source = id)
    for (e in out) store.write(e)
    return out
  }
}
@Module
@InstallIn(SingletonComponent::class)
abstract class HcBindings {
  @Binds
  @IntoSet
  abstract fun bind(p: HealthConnectPlugin): Plugin
}
