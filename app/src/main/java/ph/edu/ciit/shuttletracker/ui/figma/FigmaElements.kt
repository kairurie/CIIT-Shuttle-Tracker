package ph.edu.ciit.shuttletracker.ui.figma

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ph.edu.ciit.shuttletracker.ui.theme.AppFont
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/**
 * A rectangle / pill / circle layer. Everything is positioned with x, y, w, h (design units, top-left origin).
 * Pass [onClick] to make it tappable. Put content (an Icon, a Text) in the trailing lambda; it is centred.
 */
@Composable
fun FigmaBox(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    color: Color = Color.Transparent,
    radius: Float = 0f,
    alpha: Float = 1f,
    borderColor: Color? = null,
    borderWidth: Float = 1f,
    shadow: Float = 0f,
    shadowColor: Color = Brand.Navy.copy(alpha = 0.16f),
    shape: Shape? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentAlignment: Alignment = Alignment.Center,
    /** Spoken by screen readers for tappable boxes. */
    label: String? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val s: Shape = shape ?: RoundedCornerShape(fdp(radius))
    var m = Modifier.figma(x, y, w, h).then(modifier)
    if (shadow > 0f) m = m.shadow(fdp(shadow), s, ambientColor = shadowColor, spotColor = shadowColor)
    m = m.background(color.copy(alpha = color.alpha * alpha), s)
    if (borderColor != null) m = m.border(fdp(borderWidth), borderColor, s)
    m = m.clip(s)
    if (onClick != null) m = m.clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
    if (label != null) m = m.semantics { contentDescription = label }
    Box(m, contentAlignment = contentAlignment, content = content)
}

/** A circle layer. (x, y) is the top-left of its bounding square. */
@Composable
fun FigmaCircle(
    x: Float,
    y: Float,
    size: Float,
    color: Color = Color.Transparent,
    alpha: Float = 1f,
    borderColor: Color? = null,
    borderWidth: Float = 1f,
    shadow: Float = 0f,
    shadowColor: Color = Brand.Navy.copy(alpha = 0.16f),
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit = {},
) = FigmaBox(
    x = x, y = y, w = size, h = size, color = color, alpha = alpha, borderColor = borderColor,
    borderWidth = borderWidth, shadow = shadow, shadowColor = shadowColor, shape = CircleShape, modifier = modifier,
    onClick = onClick, content = content,
)

/**
 * A text layer. (x, y) is the top-left of the text. Give [w] to make it wrap / align inside a fixed width,
 * leave it null for a single line.
 */
@Composable
fun FigmaText(
    text: String,
    x: Float,
    y: Float,
    size: Float,
    color: Color = Color.White,
    weight: FontWeight = FontWeight.Normal,
    w: Float? = null,
    h: Float? = null,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
    letterSpacing: Float = 0f,
    lineHeight: Float? = null,
    italic: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = Modifier.figma(x, y, w, h).then(modifier),
        color = color,
        fontSize = fsp(maxOf(size, MIN_TEXT)),
        fontWeight = weight,
        fontFamily = AppFont,
        fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
        textAlign = align,
        maxLines = maxLines,
        softWrap = w != null,
        overflow = TextOverflow.Clip,
        letterSpacing = fsp(letterSpacing),
        lineHeight = if (lineHeight != null) fsp(lineHeight) else TextUnit.Unspecified,
    )
}

/** A vector icon layer. */
@Composable
fun FigmaIcon(
    icon: ImageVector,
    x: Float,
    y: Float,
    size: Float,
    tint: Color = Color.White,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = tint,
        modifier = Modifier.figma(x, y, size, size).then(modifier),
    )
}

/** An image layer from res/drawable-nodpi. */
@Composable
fun FigmaImage(
    @DrawableRes res: Int,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    radius: Float = 0f,
    contentScale: ContentScale = ContentScale.Crop,
    alpha: Float = 1f,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painterResource(res),
        contentDescription = contentDescription,
        modifier = Modifier.figma(x, y, w, h).then(modifier).clip(RoundedCornerShape(fdp(radius))),
        contentScale = contentScale,
        alpha = alpha,
    )
}

/** A filled button with centred text. */
@Composable
fun FigmaButton(
    text: String,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    onClick: () -> Unit,
    background: Color = Brand.Navy,
    contentColor: Color = Color.White,
    radius: Float = 20f,
    textSize: Float = 16f,
    weight: FontWeight = FontWeight.Bold,
    enabled: Boolean = true,
    borderColor: Color? = null,
    modifier: Modifier = Modifier,
) {
    FigmaBox(
        x = x, y = y, w = w, h = h, color = background, radius = radius,
        alpha = if (enabled) 1f else 0.55f, borderColor = borderColor, modifier = modifier,
        onClick = if (enabled) onClick else null, label = text,
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = fsp(maxOf(textSize, MIN_TEXT)),
            fontWeight = weight,
            fontFamily = AppFont,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}
