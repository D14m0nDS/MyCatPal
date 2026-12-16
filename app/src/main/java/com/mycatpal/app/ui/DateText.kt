package com.mycatpal.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** e.g. "16 Dec 2026" / "16.12.2026 г." in the current per-app locale. */
@Composable
@ReadOnlyComposable
fun mediumDateText(date: LocalDate): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(currentLocale()).format(date)
