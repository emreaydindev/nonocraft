package com.neilb.nonocraft.presentation.model

/** The server names silent guests `guest_<hex>` (a reserved prefix); the UI shows "Guest" instead. */
fun isGuestName(username: String?): Boolean = username?.startsWith("guest_") == true
