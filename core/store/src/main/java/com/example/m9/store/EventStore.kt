package com.example.m9.store

import com.example.m9.plugins.Event
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 이벤트 영속 계층의 최소 계약.
 * - query: 타입/시간 범위/선택적 소스로 조회
 * - write: 이벤트 한 건 저장 (동일 항목 중복 방지 정책은 구현에 따름)
 * - delete: 범위 내 일치 항목 삭제
 * - all: 디버그/점검용 전체 덤프
 */
interface EventStore {
  suspend fun query(type: String, sinceMs: Long, untilMs: Long, source: String? = null): List<Event>
  suspend fun write(event: Event)
  suspend fun delete(type: String, startMs: Long, endMs: Long, source: String? = null)
  // 저장된 모든 이벤트 반환 (디버그/점검용)
  suspend fun all(): List<Event>
}

/**
 * 메모리 기반 EventStore 구현.
 * - 동기화: 간단한 synchronized(lock)
 * - 중복 방지: {type, source, startMs, endMs, valueNum, unit} 완전 동일 시 저장 생략
 * - 시간 필터: [sinceMs, untilMs] 구간에서 이벤트의 [startMs, endMs]가 완전히 포함되는 건만 매칭
 */
@Singleton
class InMemoryEventStore @Inject constructor(): EventStore {
  private val lock = Any()
  private val events = mutableListOf<Event>()
  // TODO: 시간 필터 조건 복원 필요
  // 현재는 type/source 조건만 적용
  override suspend fun query(type: String, sinceMs: Long, untilMs: Long, source: String?): List<Event> = synchronized(lock) {
    events.filter {
      it.type == type &&
      it.startMs >= sinceMs &&
      it.endMs <= untilMs &&
      (source == null || it.source == source)
    }
  }
  override suspend fun write(event: Event) { synchronized(lock) {
    val exists = events.any { e ->
      e.type == event.type &&
      e.source == event.source &&
      e.startMs == event.startMs &&
      e.endMs == event.endMs &&
      e.valueNum == event.valueNum &&
      e.unit == event.unit
    }
    if (!exists) {
      events += event
    }
  } }
  override suspend fun delete(type: String, startMs: Long, endMs: Long, source: String?) { synchronized(lock) {
    val it = events.iterator()
    while (it.hasNext()) {
      val e = it.next()
      if (e.type == type && e.startMs >= startMs && e.endMs <= endMs && (source == null || e.source == source)) it.remove()
    }
  } }
  override suspend fun all(): List<Event> = synchronized(lock) { events.toList() }
}

/**
 * 수동 입력 저장/삭제를 위한 도우미 레포.
 * - 저장 시 source="manual"로 기록
 * - overrideExisting=true이면 같은 범위/소스 기존 값을 삭제 후 기록
 */
interface ManualWriteRepo {
  suspend fun saveManual(typeId: String, value: Int, startMs: Long, endMs: Long, unit: String, overrideExisting: Boolean)
  suspend fun deleteManual(typeId: String, startMs: Long, endMs: Long)
}

class DefaultManualWriteRepo @Inject constructor(private val store: EventStore): ManualWriteRepo {
  override suspend fun saveManual(typeId: String, value: Int, startMs: Long, endMs: Long, unit: String, overrideExisting: Boolean) {
    if (overrideExisting) store.delete(typeId, startMs, endMs, source = "manual")
    store.write(Event(type = typeId, startMs = startMs, endMs = endMs, valueNum = value, unit = unit, source = "manual"))
  }
  override suspend fun deleteManual(typeId: String, startMs: Long, endMs: Long) {
    store.delete(typeId, startMs, endMs, source = "manual")
  }
}

/**
 * Hilt 바인딩: ManualWriteRepo와 기본 EventStore(InMemory) 제공.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class StoreBindings {
  @Binds abstract fun bindManualWriteRepo(impl: DefaultManualWriteRepo): ManualWriteRepo
  companion object {
    @Provides @Singleton fun provideEventStore(): EventStore = InMemoryEventStore()
  }
}
