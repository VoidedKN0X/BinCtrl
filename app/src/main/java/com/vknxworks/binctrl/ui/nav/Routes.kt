package com.vknxworks.binctrl.ui.nav

import kotlinx.serialization.Serializable

// Tabs
@Serializable data object UpcomingRoute
@Serializable data object CalendarRoute
@Serializable data object GuideRoute
@Serializable data object ParksRoute

// Opened from the profile picture: the You page, and Settings and Addresses from there
@Serializable data object YouRoute
@Serializable data object SettingsRoute
@Serializable data object AddressesRoute

// Adding an address: postcode, street, house number
@Serializable data object AddZipcodeRoute
@Serializable data class AddStreetRoute(val zipcodeId: String, val code: String, val city: String)
@Serializable data class AddNumberRoute(val zipcodeId: String, val code: String, val city: String, val streetId: String, val street: String)

/** A level of a fraction's sorting guide ([path]: indices into the tree, "0/2"; empty for the top). */
@Serializable data class GuideListRoute(val fraction: Int, val path: String = "")
/** One entry of the sorting guide. */
@Serializable data class GuideEntryRoute(val fraction: Int, val path: String)

/** The [index]th recycling park of the address on screen. */
@Serializable data class ParkRoute(val index: Int)
/** Glass bins, Bebat points and thrift stores. */
@Serializable data object PointsRoute
/** The collection point picked in [PointsRoute]. */
@Serializable data object PointRoute
