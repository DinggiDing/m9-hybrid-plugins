package com.example.m9.plugins.hc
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
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class HealthConnectPlugin @Inject constructor(private val store: EventStore) : Plugin {
  override val id = "health_connect"
  override val types = setOf("steps","sleep","activity")
  override suspend fun pull(type:String, sinceMs:Long, untilMs:Long): List<Event> {
    val dayMs = TimeUnit.DAYS.toMillis(1)
    val startDay = sinceMs / dayMs
    val endDay = ((untilMs - 1) / dayMs).coerceAtLeast(startDay)
    val out = mutableListOf<Event>()

    when (type) {
      "steps" -> {
        for (d in startDay..endDay) {
          val s = d * dayMs; val e = s + 1
          val value = 7000 + ((d % 4).toInt()) * 800 // 7,000~9,400 보
          out += Event("steps", s, e, value, "steps", source = id)
        }
      }
      "sleep" -> {
        for (d in startDay..endDay) {
          val s = d * dayMs; val e = s + 1
          val minutes = 420 + ((d % 3).toInt()) * 30 // 7h~8h30m (420~510분)
          out += Event("sleep", s, e, minutes, "min", source = id)
        }
      }
      else -> {
        // 지원하지 않는 타입은 빈 리스트
        return emptyList()
      }
    }

    // 사람이 읽기 쉬운 프리뷰 로그 (start/end를 로컬 시간으로 표시)
    runCatching {
      val zone = ZoneId.systemDefault()
      val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
      val preview = out.joinToString(separator = "\n") { e ->
        val s = Instant.ofEpochMilli(e.startMs).atZone(zone).format(fmt)
        val t = Instant.ofEpochMilli(e.endMs).atZone(zone).format(fmt)
        "- ${e.type}  ${s} ~ ${t}  value=${e.valueNum}${e.unit?.let { " $it" } ?: ""}  src=${e.source}"
      }
      Log.d("HealthConnect", "pull type=$type count=${out.size}\n$preview")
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
