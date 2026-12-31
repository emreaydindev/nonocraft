package com.neilb.nonocraft.common

import platform.Foundation.NSBundle
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarIdentifierGregorian
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.NSTimeZone
import platform.Foundation.NSUserDefaults
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.localTimeZone

actual fun localDateIso(epochMillis: Long): String {
    val formatter = NSDateFormatter().apply {
        dateFormat = "yyyy-MM-dd"
        locale = NSLocale(localeIdentifier = "en_US_POSIX")
        calendar = NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian)
        timeZone = NSTimeZone.localTimeZone
    }
    return formatter.stringFromDate(NSDate.dateWithTimeIntervalSince1970(epochMillis / 1000.0))
}

actual fun utcOffsetMinutes(epochMillis: Long): Int =
    (NSTimeZone.localTimeZone.secondsFromGMTForDate(NSDate.dateWithTimeIntervalSince1970(epochMillis / 1000.0)) / 60).toInt()

/** The language picked in Settings (`L10n.setLanguage` saves it) counts at once; the bundle follows on the next launch. */
actual fun appLanguageTag(): String = NSUserDefaults.standardUserDefaults.stringForKey("app_language")
    ?: NSBundle.mainBundle.preferredLocalizations.firstOrNull() as? String ?: "en"
