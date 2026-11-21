package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
object YouTubeModRoute

@Serializable
object ModsRoute

@Serializable
object HomeRoute

@Serializable
object ExploreRoute

@Serializable
object LibraryRoute

@Serializable
object OfflineRoute

@Serializable
data class WatchRoute(val videoId: String)

@Serializable
object ProfileRoute

@Serializable
object LogoDesignerRoute
