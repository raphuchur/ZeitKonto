package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.PdfPreviewRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private sealed class PdfRenderState {
    data object Loading : PdfRenderState()
    data class Ready(val pages: List<Bitmap>) : PdfRenderState()
    data class Error(val message: String) : PdfRenderState()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfPreviewDialog(
    request: PdfPreviewRequest,
    onDismiss: () -> Unit,
    onOpenExternal: () -> Unit,
    onSaveClick: () -> Unit,
    onShareClick: () -> Unit
) {
    var renderState by remember(request.file.absolutePath) {
        mutableStateOf<PdfRenderState>(PdfRenderState.Loading)
    }
    var zoomScale by remember(request.file.absolutePath) { mutableFloatStateOf(1f) }

    LaunchedEffect(request.file.absolutePath, request.file.lastModified()) {
        renderState = PdfRenderState.Loading
        renderState = runCatching {
            withContext(Dispatchers.IO) {
                renderPdfPages(request.file)
            }
        }.fold(
            onSuccess = { bitmaps ->
                if (bitmaps.isEmpty()) {
                    PdfRenderState.Error("PDF enthält keine darstellbaren Seiten.")
                } else {
                    PdfRenderState.Ready(bitmaps)
                }
            },
            onFailure = { err ->
                PdfRenderState.Error(err.localizedMessage ?: "PDF konnte nicht gerendert werden.")
            }
        )
    }

    DisposableEffect(renderState) {
        val bitmapsToClean = (renderState as? PdfRenderState.Ready)?.pages.orEmpty()
        onDispose {
            bitmapsToClean.forEach { bitmap ->
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
    }

    val pageCount = (renderState as? PdfRenderState.Ready)?.pages?.size

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("pdf_preview_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.cd_close)
                                )
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = request.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (pageCount != null) {
                                        stringResource(
                                            R.string.pdf_preview_subtitle_pages,
                                            pageCount,
                                            request.fileName
                                        )
                                    } else {
                                        request.fileName
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = onOpenExternal,
                                modifier = Modifier.testTag("pdf_preview_open_external_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = stringResource(R.string.cd_pdf_open_external)
                                )
                            }
                            IconButton(
                                onClick = onShareClick,
                                modifier = Modifier.testTag("pdf_preview_share_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = stringResource(R.string.action_pdf_share)
                                )
                            }
                            IconButton(
                                onClick = onSaveClick,
                                modifier = Modifier.testTag("pdf_preview_save_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = stringResource(R.string.action_pdf_save)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                },
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (val state = renderState) {
                        PdfRenderState.Loading -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = stringResource(R.string.pdf_preview_loading),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is PdfRenderState.Error -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Button(
                                    onClick = onOpenExternal,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.pdf_preview_open_external))
                                }
                            }
                        }

                        is PdfRenderState.Ready -> {
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val basePageWidth = (maxWidth - 28.dp).coerceAtLeast(240.dp)
                                val scaledWidth = basePageWidth * zoomScale
                                val horizontalScroll = rememberScrollState()

                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 14.dp,
                                        end = 14.dp,
                                        top = 14.dp,
                                        bottom = 84.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    itemsIndexed(
                                        items = state.pages,
                                        key = { index, _ -> index }
                                    ) { index, bitmap ->
                                        val aspectRatio = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .then(
                                                        if (zoomScale > 1f) {
                                                            Modifier.horizontalScroll(horizontalScroll)
                                                        } else {
                                                            Modifier
                                                        }
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = androidx.compose.ui.graphics.Color.White,
                                                    tonalElevation = 2.dp,
                                                    shadowElevation = 3.dp,
                                                    border = BorderStroke(
                                                        1.dp,
                                                        MaterialTheme.colorScheme.outlineVariant
                                                    ),
                                                    modifier = Modifier
                                                        .width(scaledWidth)
                                                        .aspectRatio(aspectRatio)
                                                ) {
                                                    Image(
                                                        bitmap = bitmap.asImageBitmap(),
                                                        contentDescription = stringResource(
                                                            R.string.pdf_preview_page_label,
                                                            index + 1,
                                                            state.pages.size
                                                        ),
                                                        contentScale = ContentScale.FillBounds,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                            }
                                            Text(
                                                text = stringResource(
                                                    R.string.pdf_preview_page_label,
                                                    index + 1,
                                                    state.pages.size
                                                ),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                // Floating Zoom Pill
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                    tonalElevation = 4.dp,
                                    shadowElevation = 4.dp,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                zoomScale = (zoomScale - 0.25f).coerceAtLeast(1f)
                                            },
                                            enabled = zoomScale > 1f,
                                            modifier = Modifier.testTag("pdf_preview_zoom_out")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.ZoomOut,
                                                contentDescription = stringResource(R.string.cd_pdf_zoom_out)
                                            )
                                        }

                                        Text(
                                            text = "${(zoomScale * 100).roundToInt()} %",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            modifier = Modifier.padding(horizontal = 6.dp)
                                        )

                                        IconButton(
                                            onClick = {
                                                zoomScale = (zoomScale + 0.25f).coerceAtMost(2.25f)
                                            },
                                            enabled = zoomScale < 2.25f,
                                            modifier = Modifier.testTag("pdf_preview_zoom_in")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.ZoomIn,
                                                contentDescription = stringResource(R.string.cd_pdf_zoom_in)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun renderPdfPages(file: File): List<Bitmap> {
    val result = mutableListOf<Bitmap>()
    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
        PdfRenderer(pfd).use { renderer ->
            val count = renderer.pageCount
            val targetWidth = when {
                count <= 8 -> 1080
                count <= 20 -> 840
                else -> 680
            }
            for (i in 0 until count) {
                renderer.openPage(i).use { page ->
                    val scale = targetWidth.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                    val targetHeight = (page.height * scale).roundToInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bitmap)
                    canvas.drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    result.add(bitmap)
                }
            }
        }
    }
    return result
}
