package com.example.chararchive

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val Overlay = Color(0xBF2D1E50)
@Composable
fun PictureBox(vm: AppViewModel, type: String, ownerId: Long) {
    val c = colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pictures = remember(vm.version) { vm.repo.pictures(type, ownerId) }
    var deleting by remember { mutableStateOf<Picture?>(null) }
    var viewing by remember { mutableStateOf<Int?>(null) }
    val tooBig = stringResource(R.string.too_big)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { vm.repo.addPicture(type, ownerId, uri) }
                if (ok) vm.refresh() else Toast.makeText(context, tooBig, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val pages = if (pictures.size < MAX_IMAGES) pictures.size + 1 else pictures.size
    val pager = rememberPagerState { pages }
    val current = pager.currentPage.coerceAtMost(pages - 1)

    Box(
        Modifier.fillMaxWidth().aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(12.dp)).background(c.placeholder),
    ) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            val picture = pictures.getOrNull(page)
            if (picture != null) {
                Photo(picture.file, Modifier.fillMaxSize().clickable { viewing = page }, maxPx = 1200)
            } else {
                Column(
                    Modifier.fillMaxSize().clickable {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }.padding(horizontal = 56.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Filled.Add, null, Modifier.size(40.dp), c.title)
                    Text(stringResource(R.string.add_picture), style = heading(23, c.title), textAlign = TextAlign.Center)
                }
            }
        }

        if (current > 0) {
            RoundButton(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous),
                Modifier.align(Alignment.CenterStart).padding(8.dp),
            ) { scope.launch { pager.animateScrollToPage(current - 1) } }
        }
        if (current < pages - 1) {
            RoundButton(
                Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next),
                Modifier.align(Alignment.CenterEnd).padding(8.dp),
            ) { scope.launch { pager.animateScrollToPage(current + 1) } }
        }
        pictures.getOrNull(current)?.let { picture ->
            RoundButton(
                Icons.Outlined.Delete, stringResource(R.string.delete),
                Modifier.align(Alignment.TopEnd).padding(8.dp),
            ) { deleting = picture }
            Text(
                "${current + 1} / ${pictures.size}",
                style = body(13, Color.White),
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                    .background(Overlay, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 2.dp),
            )
        }
    }

    viewing?.let { start ->
        PictureViewer(pictures, start) { viewing = null }
    }

    deleting?.let { picture ->
        ConfirmDialog(
            stringResource(R.string.warn_picture),
            onYes = {
                vm.repo.deletePicture(picture)
                vm.refresh()
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = modifier.size(40.dp).background(Overlay, CircleShape)) {
        Icon(icon, label, tint = Color.White)
    }
}

@Composable
private fun PictureViewer(pictures: List<Picture>, start: Int, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(initialPage = start) { pictures.size }
    val saved = stringResource(R.string.saved)
    val failed = stringResource(R.string.save_failed)
    var pending by remember { mutableStateOf<File?>(null) }

    fun report(ok: Boolean) {
        Toast.makeText(context, if (ok) saved else failed, Toast.LENGTH_SHORT).show()
    }

    val createFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/*")) { uri ->
        val file = pending
        if (uri != null && file != null) {
            scope.launch { report(withContext(Dispatchers.IO) { copyTo(context, file, uri) }) }
        }
    }

    fun save() {
        val file = pictures[pager.currentPage].file
        val mime = mimeOf(file)
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "jpg"
        val name = "CharArchive_${file.nameWithoutExtension}.$extension"
        if (Build.VERSION.SDK_INT >= 29) {
            scope.launch { report(withContext(Dispatchers.IO) { saveToGallery(context, file, name, mime) }) }
        } else {
            pending = file
            createFile.launch(name)
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xFF0E0B16))) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                ZoomablePhoto(pictures[page].file, active = pager.settledPage == page)
            }
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, stringResource(R.string.close), tint = Color.White)
                }
                Text(
                    "${pager.currentPage + 1} / ${pictures.size}",
                    style = heading(21, Color.White),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    stringResource(R.string.save),
                    style = heading(18, Color.White),
                    modifier = Modifier.clip(RoundedCornerShape(20.dp))
                        .border(2.dp, Color.White, RoundedCornerShape(20.dp))
                        .clickable { save() }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun ZoomablePhoto(file: File, active: Boolean) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(active) {
        if (!active) {
            scale = 1f
            offset = Offset.Zero
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = {
                    scale = if (scale > 1f) 1f else 2.5f
                    offset = Offset.Zero
                })
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.count { it.pressed } >= 2 || scale > 1f) {
                            scale = (scale * event.calculateZoom()).coerceIn(1f, 5f)
                            val maxX = size.width * (scale - 1f) / 2f
                            val maxY = size.height * (scale - 1f) / 2f
                            val moved = offset + event.calculatePan()
                            offset = Offset(moved.x.coerceIn(-maxX, maxX), moved.y.coerceIn(-maxY, maxY))
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        Photo(
            file,
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            },
            scale = ContentScale.Fit,
            maxPx = 2048,
            background = Color.Transparent,
        )
    }
}

private fun mimeOf(file: File): String {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, options)
    return options.outMimeType ?: "image/jpeg"
}

private fun copyTo(context: Context, file: File, uri: Uri): Boolean = runCatching {
    context.contentResolver.openOutputStream(uri)!!.use { output ->
        file.inputStream().use { it.copyTo(output) }
    }
}.isSuccess

private fun saveToGallery(context: Context, file: File, name: String, mime: String): Boolean {
    if (Build.VERSION.SDK_INT < 29) return false
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, name)
        put(MediaStore.Images.Media.MIME_TYPE, mime)
        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/CharArchive")
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
    val ok = copyTo(context, file, uri)
    if (!ok) context.contentResolver.delete(uri, null, null)
    return ok
}
