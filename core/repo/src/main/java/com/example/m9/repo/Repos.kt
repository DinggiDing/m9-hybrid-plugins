package com.example.m9.repo
import com.example.m9.plugins.Plugin
import com.example.m9.plugins.Event
import com.example.m9.registry.PrioritySpec
import java.time.*
import java.time.temporal.ChronoUnit
import android.util.Log
import com.example.m9.store.EventStore

/**
 * 단일 지표 값을 조회하는 계약.
 * - metric 예: "steps.sum" (접두 type 기반으로 조회)
 * - range 예: "today", "7d", "4w"
 * 구현은 EventStore를 우선 읽고, 없으면 플러그인에서 pull 후 저장/반환한다.
 */
interface MetricsRepo { suspend fun get(metric:String, range:String): Number }

/**
 * 시계열 값을 조회하는 계약.
 * - series 예: "steps.daily"
 * - groupBy: 현재는 일 단위만 지원("day")
 */
interface SeriesRepo  { suspend fun get(series:String, range:String, groupBy:String): List<Pair<String, Number>> }

/**
 * 소스별 합계를 반환하는 계약.
 * - excludeSources: 특정 소스를 합계에서 제외
 */
interface BreakdownRepo { suspend fun breakdown(type:String, sinceMs:Long, untilMs:Long, excludeSources:Set<String> = emptySet()): List<Pair<String, Int>> }

/**
 * 기본 MetricsRepo 구현.
 * 정책:
 * 1) EventStore에서 우선 선택(수동 "manual" 소스 최우선, 이후 PrioritySpec 순서)
 * 2) 없으면 플러그인 순회하여 pull, 필요 시 EventStore 동기화 후 반환
 */
class DefaultMetricsRepo(
  private val plugins: List<Plugin>,
  private val priority: PrioritySpec,
  private val store: EventStore
): MetricsRepo {
  override suspend fun get(metric:String, range:String): Number {
    val type = metric.substringBefore('.')
    Log.d("Repos", "MetricsRepo-get metric=$metric type=$type range=$range")
    val now = System.currentTimeMillis()
    val (since, until) = computeBounds(range, now)
    // 1) EventStore에서 우선 읽기 (manual 우선, 그 다음 priority 순)
    val fromStore = pickFromStore(type, since, until)
    if (fromStore.isNotEmpty()) return fromStore.sumOf { it.valueNum }
//    // 2) Store에 없으면 플러그인에서 가져오고(플러그인이 Store에 적재하도록 구현됨) 값 반환
//    val pulled = pullByPriority(type, since, until)
//    if (pulled.isNotEmpty()) return pulled.sumOf { it.valueNum }
    return 0
  }
  /** EventStore에서 우선순위 정책에 따라 이벤트를 선택한다. */
  private suspend fun pickFromStore(type:String, since:Long, until:Long): List<Event> {
    // manual 우선
    val manual = store.query(type, since, until, source = "manual")
    val a = truncateToDay(since, ZoneId.systemDefault())
    val b = truncateToDay(until, ZoneId.systemDefault())
    if (manual.isNotEmpty()) {
      Log.d("Repos", "MetricsRepo[$type] using store(manual) with ${manual.size} events")
      return manual
    }
    // priority 순서로 소스별 조회
    val order = priority.overrides[type] ?: priority.default
    for (id in order) {
      val list = store.query(type, since, until, source = id)
      if (list.isNotEmpty()) {
        Log.d("Repos", "MetricsRepo[$type] using store($id) with ${list.size} events")
        return list
      }
    }
    return emptyList()
  }
  /** PrioritySpec 순서로 플러그인에 pull을 요청하고, 가장 먼저 데이터를 준 소스를 채택한다. */
  private suspend fun pullByPriority(type:String, since:Long, until:Long): List<Event> {
    // manual 플러그인은 pull이 store에서 읽기만 하므로 우선순위 적용은 외부 소스 대상
    val order = priority.overrides[type] ?: priority.default
    for (id in order) {
      val p = plugins.find { it.id == id } ?: continue
      val pulled = runCatching { p.pull(type, since, until) }.getOrElse { emptyList() }
      Log.d("Repos", "MetricsRepo-pullByPriority type=$type plugin=${p.id} pulled=${pulled.size}")
      if (pulled.isNotEmpty()) return pulled
    }
    return emptyList()
  }
}

/**
 * 기본 SeriesRepo 구현: day 단위 버킷으로 그룹핑.
 * - Manual 값이 우선이고, Manual이 없는 날짜만 다른 소스로 우선순위에 따라 채움.
 */
class DefaultSeriesRepo(
  private val plugins: List<Plugin>,
  private val priority: PrioritySpec,
  private val store: EventStore
): SeriesRepo {
  override suspend fun get(series:String, range:String, groupBy:String): List<Pair<String, Number>> {
    val type = series.substringBefore('.')
    val now = System.currentTimeMillis()
    val (since, until) = computeBounds(range, now)

    val zone = ZoneId.systemDefault()
    val buckets = linkedMapOf<String, Int>()

    // 날짜별 빈 버킷 생성
    var cursor = truncateToDay(since, zone)
    val endDay = truncateToDay(until - 1, zone)
    while (!cursor.isAfter(endDay)) {
      buckets[cursor.toLocalDate().toString()] = 0
      cursor = cursor.plusDays(1)
    }

    // 1. Manual 값들로 먼저 채움
    fillWithManualValues(buckets, type, since, until, zone)

    // 2. Manual 값이 없는 날짜들을 우선순위 순서로 채움
    fillEmptyDatesWithPriorityOrder(buckets, type, since, until, zone)

    return buckets.entries.map { it.key to it.value }
  }

  /**
   * Manual 값들로 버킷을 먼저 채움
   */
  private suspend fun fillWithManualValues(buckets: MutableMap<String, Int>, type: String, since: Long, until: Long, zone: ZoneId) {
    val manualEvents = store.query(type, since, until, source = "manual")
    Log.d("Repos", "SeriesRepo[$type] found ${manualEvents.size} manual events")

    for (event in manualEvents) {
      val dateKey = Instant.ofEpochMilli(event.startMs).atZone(zone).toLocalDate().toString()
      if (buckets.containsKey(dateKey)) {
        buckets[dateKey] = (buckets[dateKey] ?: 0) + event.valueNum
        Log.d("Repos", "SeriesRepo[$type] set manual value for $dateKey: ${buckets[dateKey]}")
      }
    }
  }

  /**
   * Manual 값이 없는(0인) 날짜들을 우선순위 순서로 채움
   */
  private suspend fun fillEmptyDatesWithPriorityOrder(buckets: MutableMap<String, Int>, type: String, since: Long, until: Long, zone: ZoneId) {
    val order = priority.overrides[type] ?: priority.default

    for (sourceId in order) {
      val sourceEvents = store.query(type, since, until, source = sourceId)
      Log.d("Repos", "SeriesRepo[$type] found ${sourceEvents.size} events from source: $sourceId")

      // 각 날짜별로 그룹핑
      val eventsByDate = sourceEvents.groupBy {
        Instant.ofEpochMilli(it.startMs).atZone(zone).toLocalDate().toString()
      }

      // Manual 값이 없는(0인) 날짜만 채움
      for ((dateKey, events) in eventsByDate) {
        if (buckets[dateKey] == 0) {  // Manual 값이 없는 경우만
          val totalValue = events.sumOf { it.valueNum }
          buckets[dateKey] = totalValue
          Log.d("Repos", "SeriesRepo[$type] filled empty date $dateKey with $totalValue from source: $sourceId")
        }
      }
    }
  }
}

/**
 * 기본 BreakdownRepo 구현: 동일 타입 이벤트를 소스별 합산.
 */
class DefaultBreakdownRepo(private val store: EventStore): BreakdownRepo {
  override suspend fun breakdown(type: String, sinceMs: Long, untilMs: Long, excludeSources: Set<String>): List<Pair<String, Int>> {
    val events = store.query(type, sinceMs, untilMs, source = null)
    if (events.isEmpty()) return emptyList()
    val sums = linkedMapOf<String, Int>()
    val bySource = events.groupBy { it.source }
    for ((src, list) in bySource) {
      if (excludeSources.contains(src)) continue
      val total = list.sumOf { it.valueNum }
      sums[src] = (sums[src] ?: 0) + total
    }
    return sums.entries.map { it.key to it.value }
  }
}

/** 범위 문자열을 ms 단위 길이로 변환. 예: "7d"->7일, "4w"->4주. */
private fun parseRangeMs(range:String): Long {
  val n = range.dropLast(1).toLongOrNull() ?: 1L
  return when(range.lastOrNull()) {
    'd'->n*24L*60*60*1000
    'w'->n*7L*24*60*60*1000
    else->24L*60*60*1000
  }
}

/**
 * range와 기준(nowMs)로 [since, until) 경계를 계산.
 * today: 오늘 0시~내일 0시, n d/w: 오늘 기준 n일/주 길이의 종료=내일 0시.
 */
private fun computeBounds(range:String, nowMs:Long): Pair<Long, Long> {
  val dayMs = 24L*60*60*1000
  val todayStart = truncateToDay(nowMs, ZoneId.systemDefault())
  val end = todayStart.plusDays(1).toInstant().toEpochMilli()
  return when {
    range.equals("today", ignoreCase = true) -> {
      val start = todayStart.toInstant().toEpochMilli()
      start to end
    }
    range.endsWith("d") -> {
      val n = range.dropLast(1).toLongOrNull() ?: 1L
      val start = end - n*dayMs
      start to end
    }
    range.endsWith("w") -> {
      val n = range.dropLast(1).toLongOrNull() ?: 1L
      val start = end - n*7L*dayMs
      start to end
    }
    else -> {
      val start = end - dayMs
      Log.d("Repos", "computeBounds branch=default (unknown format) startMs=$start endMs=$end")
      start to end
    }
  }
}

/** UTC가 아닌 시스템 타임존 기준으로 일 단위로 내림(truncate) */
fun truncateToDay(
  ms:Long, zone:ZoneId
): ZonedDateTime = Instant.ofEpochMilli(ms).atZone(zone).truncatedTo(ChronoUnit.DAYS)
