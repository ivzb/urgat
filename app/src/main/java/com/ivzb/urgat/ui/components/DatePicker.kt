package com.ivzb.urgat.ui.components

import android.app.DatePickerDialog
import android.view.ContextThemeWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.ivzb.urgat.util.format
import com.ivzb.urgat.util.toLocalDate
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun DatePicker(
    timestamp: Long,
    onTimestampSelected: (Long) -> Unit,
    content: @Composable (selectedDate: String, showDatePicker: () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val selectedDate = remember(timestamp) {
        timestamp.toLocalDate()
    }
    val formattedDate = remember(selectedDate) {
        selectedDate.format()
    }
    val isDarkTheme = isSystemInDarkTheme()
    val currentOnTimestampSelected by rememberUpdatedState(onTimestampSelected)

    // the platform dialog inflates its views when constructed, so it is only built when shown
    val showDatePicker = remember(context, isDarkTheme, selectedDate) {
        {
            val themedContext = ContextThemeWrapper(
                context,
                if (isDarkTheme) {
                    android.R.style.ThemeOverlay_Material_Dark
                } else {
                    android.R.style.ThemeOverlay_Material_Light
                }
            )

            DatePickerDialog(
                themedContext,
                { _, year, month, dayOfMonth ->
                    val pickedDate = LocalDate.of(year, month + 1, dayOfMonth)
                    val pickedMillis = pickedDate
                        .atStartOfDay(ZoneId.systemDefault())
                        .toInstant()
                        .toEpochMilli()

                    currentOnTimestampSelected(pickedMillis)
                },
                selectedDate.year,
                selectedDate.monthValue - 1,
                selectedDate.dayOfMonth
            ).show()
        }
    }

    content(formattedDate, showDatePicker)
}
