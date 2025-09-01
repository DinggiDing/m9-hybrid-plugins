package com.example.m9.plugins.sh
import com.example.m9.plugins.*
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import com.example.m9.store.EventStore

/**
 * Samsung Health 연동 플러그인(샘플 구현).
 * - id: "samsung_health"
 * - types: steps/sleep/activity 중 샘플로 steps만 생성
 * - pull: 지정 범위의 일 단위 steps를 생성하고, 범위/소스 중복을 정리 후 EventStore에 적재한 뒤 반환한다.
 */
class SamsungHealthPlugin @Inject constructor(private val store: EventStore) : Plugin {
  override val id = "samsung_health"
  override val types = setOf("steps","sleep","activity")
  override suspend fun pull(type:String, sinceMs:Long, untilMs:Long): List<Event> {
    if (type != "steps") return emptyList()
    val dayMs = TimeUnit.DAYS.toMillis(1)
    val start = sinceMs / dayMs
    val end = ((untilMs-1)/dayMs).coerceAtLeast(start)
    val out = mutableListOf<Event>()
    for (d in start..end) {
      val s = d*dayMs; val e = s+dayMs
      val value = 6200 + ((d % 5).toInt())*500
      out += Event("steps", s, e, value, "steps", source = id)
    }
    // EventStore에 동기화: 동일 범위/소스 데이터 정리 후 저장
    store.delete(type, sinceMs, untilMs, source = id)
    for (e in out) store.write(e)
    return out
  }
}
@Module @InstallIn(SingletonComponent::class) abstract class ShBindings {
  /** SamsungHealthPlugin을 Plugin 집합에 바인딩 */
  @Binds @IntoSet abstract fun bind(p: SamsungHealthPlugin): Plugin
}
