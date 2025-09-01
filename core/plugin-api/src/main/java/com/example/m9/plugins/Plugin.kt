package com.example.m9.plugins

/**
 * 단일 측정 이벤트.
 * - type: 예) "steps", "sleep" 등 이벤트 종류
 * - startMs/endMs: 측정 구간(ms). 일반적으로 [startMs, endMs) 일(day) 단위 버킷을 사용
 * - valueNum: 수치 값 (정수)
 * - unit: 값의 단위 (예: "steps", "min", "kcal")
 * - source: 데이터 출처(플러그인 ID 또는 "manual")
 */
data class Event(
    val type:String,
    val startMs:Long,
    val endMs:Long,
    val valueNum:Int,
    val unit:String,
    val source:String
)

/**
 * 데이터 제공 플러그인 계약.
 * - id: 소스 고유 ID (예: "samsung_health", "manual")
 * - types: 이 플러그인이 제공하는 이벤트 타입 집합
 * - pull: [sinceMs, untilMs) 범위 데이터를 가져와 반환. 필요 시 EventStore에 적재하는 것은 구현 선택이나,
 *         기본 레포는 EventStore 우선 읽기 정책이므로, pull 구현이 EventStore와 동기화하도록 권장합니다.
 */
interface Plugin {
    val id:String
    val types:Set<String>
    suspend fun pull(type:String, sinceMs:Long, untilMs:Long): List<Event>
}
