package com.example.m9
import com.example.m9.repo.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import com.example.m9.store.EventStore

/**
 * 화면 바인딩 컨텍스트: 권한/사용자 응답/로컬 상태 등을 포함.
 */
data class BindingCtx(
  val permissions: Map<String, Boolean> = emptyMap(),
  val answers: Map<String, Any?> = emptyMap(),
  val state: Map<String, Any?> = emptyMap()
)

/**
 * 간단한 UI ViewModel
 * - ctx: 화면 바인딩 컨텍스트
 * - refresh: Pull-to-Refresh와 같은 외부 트리거를 위한 카운터
 */
class UiViewModel {
  private val _ctx = MutableStateFlow(BindingCtx())
  val ctx: StateFlow<BindingCtx> = _ctx
  private val _refresh = MutableStateFlow(0)
  val refresh: StateFlow<Int> = _refresh
  fun setAnswer(id:String, value:Any?) {
    val a=_ctx.value.answers.toMutableMap()
    a[id]=value
    _ctx.value=_ctx.value.copy(answers=a)
  }
  fun refreshNow() { _refresh.value = _refresh.value + 1 }
}

/**
 * 앱 전역에서 사용하는 데이터 레포지토리 모음.
 * - metrics/series/breakdown: 읽기 전용 레포지토리
 * - manual: 수동 입력 저장/삭제용
 * - eventStore: 디버그/도구용 직접 접근 핸들
 */
data class Repos(
  val metrics: MetricsRepo,
  val series: SeriesRepo,
  val breakdown: BreakdownRepo,
  val manual: com.example.m9.store.ManualWriteRepo,
  val eventStore: EventStore,
  val pluginIds: Set<String> // 활성 플러그인 ID 집합
)
