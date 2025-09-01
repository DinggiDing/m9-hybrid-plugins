package com.example.m9.plugins.ext
import com.example.m9.plugins.*
import java.util.concurrent.TimeUnit

class ExternalSamplePlugin : Plugin {
  override val id = "ext_sample"
  override val types = setOf("steps")
  override suspend fun pull(type:String, sinceMs:Long, untilMs:Long): List<Event> {
    if (type != "steps") return emptyList()
    val dayMs = TimeUnit.DAYS.toMillis(1)
    val start = sinceMs / dayMs
    val end = ((untilMs-1)/dayMs).coerceAtLeast(start)
    val out = mutableListOf<Event>()
    for (d in start..end) {
      val s = d*dayMs; val e = s+dayMs
      val value = 4000 + ((d % 2).toInt())*200
      out += Event("steps", s, e, value, "steps", source = id)
    }
    return out
  }
}
