package com.example.m9.plugins.manual

import com.example.m9.plugins.Event
import com.example.m9.plugins.Plugin
import com.example.m9.store.EventStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/**
 * 수동 입력 소스 플러그인.
 * - id: "manual"
 * - 역할: EventStore에 사용자가 직접 저장한 수동 이벤트를 조회(pull)만 한다.
 * - pull: 항상 EventStore에서 source="manual"만 필터링하여 반환.
 */
class ManualPlugin @Inject constructor(private val store: EventStore): Plugin {
  override val id: String = "manual"
  override val types: Set<String> = setOf("steps","sleep","activity")
  override suspend fun pull(type: String, sinceMs: Long, untilMs: Long): List<Event> {
    if (!types.contains(type)) return emptyList()
    return store.query(type, sinceMs, untilMs, source = id)
  }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ManualBindings {
  @Binds @IntoSet abstract fun bind(p: ManualPlugin): Plugin
}
