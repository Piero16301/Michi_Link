package com.pmorales.michi.link.data.wearable

object DataLayerConstants {
    const val COLLARS_SYNC_PATH = "/michi_link/collars_sync"
    const val LANGUAGE_SYNC_PATH = "/michi_link/language_sync"
    const val WEAR_STATUS_PATH = "/michi_link/wear_status"

    const val MESSAGE_COLLAR_ADDED = "/michi_link/collar_added"
    const val MESSAGE_COLLAR_REMOVED = "/michi_link/collar_removed"
    const val MESSAGE_COLLAR_SELECTED = "/michi_link/collar_selected"
    const val MESSAGE_LANGUAGE_CHANGED = "/michi_link/language_changed"
    const val MESSAGE_REQUEST_SYNC = "/michi_link/request_sync"

    const val KEY_COLLARS = "collars"
    const val KEY_SELECTED_COLLAR_ID = "selected_collar_id"
    const val KEY_LANGUAGE = "language"
    const val KEY_WEAR_ACTIVE = "wear_app_active"
    const val KEY_SUBSCRIBED_COLLARS = "subscribed_collars"
    const val KEY_TIMESTAMP = "timestamp"

    const val WEAR_CAPABILITY = "michi_link_wear_app"
    const val PHONE_CAPABILITY = "michi_link_phone_app"
}
