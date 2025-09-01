package com.example.m9
import android.annotation.SuppressLint
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import kotlinx.serialization.decodeFromString
@SuppressLint("UnsafeOptInUsageError")
@Serializable data class ProjectUi(
  val version:String="1.0.0",
  val projectId:String,
  val screens:List<Screen>
)
@SuppressLint("UnsafeOptInUsageError")
@Serializable data class Screen(
  val id:String,
  val title:String,
  val visibleWhen:VisibleWhen?=null,
  val children:List<Node>
)
@SuppressLint("UnsafeOptInUsageError")
@Serializable data class VisibleWhen(
  val path:String,
  val op:String="==",
  val value: JsonElement
)
@SuppressLint("UnsafeOptInUsageError")
@Serializable data class Node(
  val type:String, val id:String, val locked:Boolean?=null, val visibleWhen:VisibleWhen?=null,
  val props: JsonObject?=null, val query: JsonElement?=null, val schedule: JsonObject?=null,
  val remindPolicy: JsonObject?=null, val actions: JsonElement?=null, val children: List<Node>?=null
)
object ManifestLoader {
  private val json = Json { ignoreUnknownKeys = true }
  fun loadProjectUi(text:String): ProjectUi = json.decodeFromString(text)
}
