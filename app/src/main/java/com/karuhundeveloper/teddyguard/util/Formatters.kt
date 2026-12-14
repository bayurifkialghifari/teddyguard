package com.karuhundeveloper.teddyguard.util

import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatNumber(value: Long): String = NumberFormat.getIntegerInstance().format(value)

fun formatQueryType(type: Int): String = when (type) {
    1 -> "A"
    28 -> "AAAA"
    5 -> "CNAME"
    12 -> "PTR"
    15 -> "MX"
    16 -> "TXT"
    33 -> "SRV"
    64 -> "SVCB"
    65 -> "HTTPS"
    else -> "TYPE$type"
}

private val logTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.getDefault())

fun formatLogTime(timestamp: Long): String =
    Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).format(logTimeFormatter)
