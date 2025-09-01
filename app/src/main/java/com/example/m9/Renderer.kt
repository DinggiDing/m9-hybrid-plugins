package com.example.m9
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState

typealias RenderFn = @Composable (node: Node, vm: UiViewModel, repos: Repos) -> Unit
object Registry {
  private val map = mutableMapOf<String, RenderFn>()
  fun register(type:String, fn:RenderFn){ map[type]=fn }
  fun get(type:String)=map[type]
}
@Composable fun RenderScreen(screen: Screen, vm: UiViewModel, repos: Repos) {
  Column(
    Modifier
      .fillMaxSize()
      .padding(16.dp)
      .verticalScroll(rememberScrollState())
  ) {
    Text(screen.title, style = MaterialTheme.typography.titleLarge); Spacer(Modifier.height(12.dp))
    for (n in screen.children) {
      Log.e("AAA","Rendering node type: ${n.type}")
      (Registry.get(n.type) ?: { node, _, _ -> Unsupported(node.type) })(n, vm, repos)
      Spacer(Modifier.height(12.dp))
    }
  }
}
@Composable private fun Unsupported(type:String){
  Surface(tonalElevation=2.dp){
    Text("Unsupported: $type", Modifier.padding(12.dp))
  }
}
