package com.example.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface DropzoneRoute {
  @Serializable data object Home : DropzoneRoute

  @Serializable data object Send : DropzoneRoute

  @Serializable data object Receive : DropzoneRoute

  @Serializable data object Transfers : DropzoneRoute

  @Serializable data object History : DropzoneRoute

  @Serializable data object Settings : DropzoneRoute
}
