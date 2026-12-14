package com.example.chararchive

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class Palette(
    val bg: Color, val gradientEnd: Color, val header: Color, val card: Color, val cardOpen: Color,
    val line: Color, val title: Color, val icon: Color, val placeholder: Color, val faint: Color,
    val field: Color, val accentText: Color,
)

val Accent = Color(0xFFC58A52)

private val LightPalette = Palette(
    bg = Color(0xFFF7F5FB), gradientEnd = Color(0xFFCFC0EE), header = Color(0xFF6F55A5),
    card = Color(0xFFECEAF4), cardOpen = Color(0xFFCBC6E0), line = Color(0xFF8C82B8),
    title = Color(0xFF4F4570), icon = Color(0xFF6F55A5), placeholder = Color(0xFFD9D9D9),
    faint = Color(0xFF8C82B8), field = Color(0xFFFFFFFF), accentText = Color(0xFF9A6330),
)

private val DarkPalette = Palette(
    bg = Color(0xFF171421), gradientEnd = Color(0xFF30274C), header = Color(0xFF524670),
    card = Color(0xFF242033), cardOpen = Color(0xFF2F2945), line = Color(0xFF6B5F93),
    title = Color(0xFFEDE8F8), icon = Color(0xFFB9A3E8), placeholder = Color(0xFF3A3550),
    faint = Color(0xFF8A80A8), field = Color(0xFF211D2D), accentText = Color(0xFFE0B477),
)

private val LocalPalette = staticCompositionLocalOf { LightPalette }

val colors: Palette
    @Composable get() = LocalPalette.current

private val Fredoka = FontFamily(
    Font(R.font.fredoka_medium, FontWeight.Medium),
    Font(R.font.fredoka_semibold, FontWeight.SemiBold),
)
private val McLaren = FontFamily(Font(R.font.mclaren))

private const val HEADING_SCALE = 0.85f

fun heading(size: Int, color: Color) = TextStyle(
    fontFamily = Fredoka, fontWeight = FontWeight.SemiBold,
    fontSize = (size * HEADING_SCALE).sp, lineHeight = (size * HEADING_SCALE * 1.15f).sp, color = color,
)

fun body(size: Int, color: Color) =
    TextStyle(fontFamily = McLaren, fontSize = size.sp, lineHeight = (size * 1.35f).sp, color = color)

@Composable
fun ArchiveTheme(dark: Boolean, content: @Composable () -> Unit) {
    val palette = if (dark) DarkPalette else LightPalette
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(
            colorScheme = if (dark) darkColorScheme(primary = palette.icon, background = palette.bg)
            else lightColorScheme(primary = palette.icon, background = palette.bg),
            content = content,
        )
    }
}

val LocalBottomSpace = compositionLocalOf { 0.dp }

@Composable
fun Page(
    title: String,
    subtitle: String? = null,
    showBack: Boolean = true,
    search: String? = null,
    onSearchChange: (String) -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    buttonText: String? = null,
    buttonIcon: ImageVector? = Icons.Filled.Add,
    onButton: () -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val c = colors
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0f to c.bg, 0.6f to c.bg, 1f to c.gradientEnd))
            .imePadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(c.header)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showBack) {
                IconButton(onClick = { backDispatcher?.onBackPressed() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Color.White)
                }
            }
            Box(Modifier.weight(1f).padding(start = 8.dp, end = 8.dp)) {
                if (search != null) {
                    SearchBar(search, onSearchChange)
                } else {
                    Column {
                        Text(title, style = heading(26, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (subtitle != null) {
                            Text(subtitle, style = heading(17, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            actions()
        }
        val density = LocalDensity.current
        var overlay by remember { mutableStateOf(0.dp) }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            CompositionLocalProvider(LocalBottomSpace provides if (buttonText != null) overlay else 0.dp) {
                content()
            }
            if (buttonText != null) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .onSizeChanged { overlay = with(density) { it.height.toDp() } }
                        .background(
                            Brush.verticalGradient(
                                0f to c.gradientEnd.copy(alpha = 0f),
                                0.55f to c.gradientEnd.copy(alpha = 0.92f),
                                1f to c.gradientEnd,
                            ),
                        ),
                ) {
                    BigButton(
                        buttonText, buttonIcon, onButton,
                        Modifier.navigationBarsPadding()
                            .padding(start = 36.dp, end = 36.dp, top = 40.dp, bottom = 24.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun BigButton(text: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 66.dp),
        shape = RoundedCornerShape(28.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White),
    ) {
        Text(
            text,
            style = heading(23, Color.White),
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (icon != null) {
            Spacer(Modifier.width(14.dp))
            Icon(icon, null, Modifier.size(34.dp))
        }
    }
}

@Composable
private fun SearchBar(value: String, onChange: (String) -> Unit) {
    val c = colors
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = body(15, c.title),
        cursorBrush = SolidColor(c.title),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        decorationBox = { field ->
            Box(
                Modifier.background(c.field, RoundedCornerShape(22.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                if (value.isEmpty()) Text(stringResource(R.string.search_hint), style = body(15, c.faint))
                field()
            }
        },
    )
}

fun Modifier.archiveCard(fill: Color, line: Color): Modifier =
    clip(RoundedCornerShape(16.dp)).background(fill).border(2.dp, line, RoundedCornerShape(16.dp))

@Composable
fun FieldCard(label: String, value: String, onEdit: () -> Unit) {
    val c = colors
    Column(
        Modifier.fillMaxWidth().archiveCard(c.card, c.line)
            .padding(start = 24.dp, end = 6.dp, top = 6.dp, bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = heading(26, c.title), modifier = Modifier.weight(1f))
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, label, tint = c.icon) }
        }
        Text(value.ifEmpty { "-" }, style = body(15, c.title), modifier = Modifier.padding(end = 16.dp))
    }
}

@Composable
fun EmptyMessage(text: String, modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier.padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = heading(26, colors.faint), textAlign = TextAlign.Center)
    }
}

@Composable
private fun rememberBitmap(file: File?, maxPx: Int): Bitmap? {
    val bitmap by produceState<Bitmap?>(null, file, maxPx) {
        value = if (file == null) null else withContext(Dispatchers.IO) {
            runCatching { decode(file, maxPx) }.getOrNull()
        }
    }
    return bitmap
}

private fun decode(file: File, maxPx: Int): Bitmap? {
    if (Build.VERSION.SDK_INT >= 28) {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            val longest = maxOf(info.size.width, info.size.height)
            decoder.setTargetSampleSize(maxOf(1, longest / maxPx))
        }
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    val options = BitmapFactory.Options().apply {
        inSampleSize = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / maxPx)
    }
    return BitmapFactory.decodeFile(file.path, options)
}

@Composable
fun Photo(
    file: File?,
    modifier: Modifier,
    scale: ContentScale = ContentScale.Crop,
    maxPx: Int = 400,
    background: Color = colors.placeholder,
) {
    val bitmap = rememberBitmap(file, maxPx)
    Box(modifier.background(background)) {
        if (bitmap != null) {
            Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = scale)
        }
    }
}

@Composable
fun ConfirmDialog(message: String, onYes: () -> Unit, onDismiss: () -> Unit) {
    val c = colors
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(c.bg)
                .border(3.dp, Color(0xFFB9A3E8), RoundedCornerShape(22.dp))
                .verticalScroll(rememberScrollState())
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.sure), style = heading(32, c.title), textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Text(message, style = body(15, c.title), textAlign = TextAlign.Center)
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                DialogButton(stringResource(R.string.yes), true, onYes, Modifier.weight(1f))
                DialogButton(stringResource(R.string.no), false, onDismiss, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DialogButton(text: String, filled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 60.dp),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(4.dp, Accent),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = if (filled) Accent else Color.Transparent),
        contentPadding = PaddingValues(8.dp),
    ) {
        Text(text, style = heading(24, if (filled) Color.White else colors.accentText), textAlign = TextAlign.Center)
    }
}
