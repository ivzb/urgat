package com.ivzb.urgat.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ivzb.urgat.R
import com.ivzb.urgat.ui.theme.UrgatTheme
import com.ivzb.urgat.ui.theme.dataColor

@Composable
fun ListItem(
    textLeft: String,
    subTextLeft: String = "",

    textRight: String = "",
    subTextRight: AnnotatedString = AnnotatedString(""),
    subTextRightCanBeEmpty: Boolean = false,

    colorIndex: Int? = null,

    trailing: (@Composable () -> Unit)? = null,

    onClick: () -> Unit = {},
) {

    Surface(
        modifier = Modifier
            .fillMaxWidth(),
        shadowElevation = 2.dp
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .leadingColorStrip(
                    color = colorIndex?.let { dataColor(it) },
                    width = dimensionResource(R.dimen.expense_category_color_width),
                ),
        ) {

            Row(
                modifier = Modifier
                    .padding(dimensionResource(R.dimen.list_item_padding)),
                verticalAlignment = Alignment.CenterVertically
            ) {

                ListItemLeftTexts(textLeft, subTextLeft)

                Spacer(modifier = Modifier.width(16.dp))

                ListItemRightTexts(textRight, subTextRight, subTextRightCanBeEmpty)

                trailing?.let {
                    Spacer(modifier = Modifier.width(8.dp))

                    it()
                }
            }
        }

    }
}

/**
 * Draws a full-height vertical strip of [color] along the start edge and pads the content past it. Does nothing if
 * [color] is null.
 *
 * The strip is drawn rather than being a `fillMaxHeight` child, which would need `IntrinsicSize.Min` on the row and an
 * extra intrinsic measure pass over its texts.
 */
private fun Modifier.leadingColorStrip(color: Color?, width: Dp): Modifier {
    if (color == null) {
        return this
    }

    return this
        .drawBehind {
            val x = if (layoutDirection == LayoutDirection.Ltr) {
                0f
            } else {
                size.width - width.toPx()
            }

            drawRect(
                color = color,
                topLeft = Offset(x, 0f),
                size = Size(width.toPx(), size.height)
            )
        }
        .padding(start = width)
}

@Composable
private fun RowScope.ListItemLeftTexts(
    textLeft: String,
    subTextLeft: String,
) {
    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.weight(1f),
    ) {

        if (textLeft.isNotBlank()) {
            Text(
                text = textLeft,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        if (subTextLeft.isNotBlank()) {
            Text(
                text = subTextLeft,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun ListItemRightTexts(
    textRight: String,
    subTextRight: AnnotatedString,
    subTextRightCanBeEmpty: Boolean,
) {
    Column(
        horizontalAlignment = Alignment.End,
    ) {
        if (textRight.isNotBlank()) {
            Text(
                text = textRight,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.End,
            )
        }

        if (subTextRight.text.isNotBlank() || subTextRightCanBeEmpty) {
            Text(
                text = subTextRight,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.End,
            )
        }
    }
}

@Preview
@DarkModePreview
@Composable
private fun ListItemPreview() {
    UrgatTheme {
        ListItem(
            textLeft = "NVDA",
            subTextLeft = "Stocks",

            textRight = "300",
            subTextRight = AnnotatedString("USD"),

            onClick = {},
        )
    }
}

@Preview
@DarkModePreview
@Composable
private fun ListItemSingleLeftText() {
    UrgatTheme {
        ListItem(
            textLeft = "NVDA",
            subTextLeft = "",

            textRight = "300",
            subTextRight = AnnotatedString("USD"),

            onClick = {},
        )
    }
}

@Preview
@DarkModePreview
@Composable
private fun ListItemSingleRightText() {
    UrgatTheme {
        ListItem(
            textLeft = "NVDA",
            subTextLeft = "Stocks",

            textRight = "300",
            subTextRight = AnnotatedString(""),

            onClick = {},
        )
    }
}

@Preview
@DarkModePreview
@Composable
private fun ListItemWithColorPreview() {
    UrgatTheme {
        ListItem(
            textLeft = "NVDA",
            subTextLeft = "Stocks",

            textRight = "300",
            subTextRight = AnnotatedString("USD"),

            colorIndex = 0,

            onClick = {},
        )
    }
}
