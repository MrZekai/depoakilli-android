package com.bangiapps.aicleaner.lab

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.bangiapps.aicleaner.BuildConfig
import com.bangiapps.aicleaner.ui.common.LinkButton
import com.bangiapps.aicleaner.ui.common.MainButton
import com.bangiapps.aicleaner.ui.common.PillButton
import com.bangiapps.aicleaner.ui.common.PillStyle
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.InkSoft
import com.bangiapps.aicleaner.ui.theme.Mint
import com.bangiapps.aicleaner.ui.theme.PageBg
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.concurrent.thread

/** The small button over the page; it can be dragged out of the way. */
internal fun addLabButton(window: Window, host: ComponentActivity, recorder: Recorder) {
    val scale = host.resources.displayMetrics.density
    val view = ComposeView(host).apply {
        tag = LAB_TAG
        setViewTreeLifecycleOwner(host)
        setViewTreeViewModelStoreOwner(host)
        setViewTreeSavedStateRegistryOwner(host)
        setContent { LabButton(recorder, onOpen = { recorder.openPanel(window) }, onDrag = { dx, dy -> drag(dx, dy) }) }
    }
    val place = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END)
    // Beside the page title, where the app has nothing to tap.
    place.topMargin = (48 * scale).toInt()
    place.marginEnd = (64 * scale).toInt()
    view.translationX = movedX
    view.translationY = movedY
    window.addContentView(view, place)
    // Below the status bar, which takes every tap on it; its height differs from phone to phone.
    view.post {
        val bar = view.rootWindowInsets?.getInsets(android.view.WindowInsets.Type.statusBars())?.top ?: return@post
        val at = IntArray(2)
        (view.parent as? View)?.getLocationInWindow(at)
        place.topMargin = (bar - at[1]).coerceAtLeast(0) + (18 * scale).toInt()
        view.layoutParams = place
    }
}

/** Where the user dragged it; the same on every page. */
private var movedX = 0f
private var movedY = 0f

/** Stays on the page and above the banner at its end. */
private fun View.drag(dx: Float, dy: Float) {
    val page = parent as? View ?: return
    translationX = (translationX + dx).coerceIn(-left.toFloat(), (page.width - right).toFloat().coerceAtLeast(0f))
    val floor = page.height - bottom - 170 * resources.displayMetrics.density
    translationY = (translationY + dy).coerceIn(-(top - 30 * resources.displayMetrics.density), floor.coerceAtLeast(0f))
    movedX = translationX
    movedY = translationY
}

@Composable
private fun LabButton(recorder: Recorder, onOpen: () -> Unit, onDrag: (Float, Float) -> Unit) {
    val live = recorder.live
    Text(
        listOfNotNull("LAB", live.fps?.toString()).joinToString(" · "),
        color = Mint,
        fontSize = 11.sp,
        fontWeight = AppWeights.Title,
        modifier = Modifier
            .pointerInput(Unit) { detectDragGestures { change, amount -> change.consume(); onDrag(amount.x, amount.y) } }
            .clip(CircleShape)
            .background(Ink.copy(alpha = .6f))
            .clickable(onClick = onOpen)
            .semantics { contentDescription = "Test Lab" }
            .padding(horizontal = 9.dp, vertical = 6.dp),
    )
    if (live.panelOpen) LabPanel(recorder, onClose = { live.panelOpen = false })
}

@Composable
private fun LabPanel(recorder: Recorder, onClose: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var summary by remember { mutableStateOf("") }
    var full by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var round by remember { mutableStateOf(0) }
    LaunchedEffect(round) {
        recorder.report { short, all ->
            summary = short
            full = all
        }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(
            Modifier.fillMaxSize().background(PageBg).systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth()) {
                Text("Test Lab", color = Ink, fontSize = 26.sp, fontWeight = AppWeights.Giant, modifier = Modifier.weight(1f))
                LinkButton("Kapat", onClick = onClose)
            }
            Text("Yalnız bu test sürümünde var. Kayıt telefonunda durur, sen göndermeden hiçbir yere gitmez. Dosya adları gizlenir, ama işaretlediğin ekranın resmi olduğu gibi eklenir.", color = InkSoft, fontSize = 14.sp, lineHeight = 20.sp)
            OutlinedTextField(note, { note = it }, label = { Text("Bu ekranda ne yanlış?") }, modifier = Modifier.fillMaxWidth())
            PillButton("Bu ekranı işaretle", style = PillStyle.SOFT, onClick = {
                recorder.mark(note)
                note = ""
                round++
                Toast.makeText(context, "İşaretlendi, rapora eklendi", Toast.LENGTH_SHORT).show()
            })
            MainButton("Raporu gönder", onClick = { save(context, recorder, full) { uri -> share(context, uri) } })
            PillButton("İndirilenler’e kaydet", style = PillStyle.SOFT, onClick = {
                save(context, recorder, full) { Toast.makeText(context, "İndirilenler klasörüne kaydedildi", Toast.LENGTH_LONG).show() }
            })
            PillButton("Özeti kopyala", style = PillStyle.SOFT, onClick = {
                context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Test Lab", summary))
                Toast.makeText(context, "Kopyalandı", Toast.LENGTH_SHORT).show()
            })
            Text(summary, color = Ink, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.fillMaxWidth().background(Color.White, androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).padding(14.dp).heightIn(min = 120.dp))
            LinkButton("Kaydı sıfırla", onClick = {
                recorder.clear()
                round++
            })
        }
    }
}

/** One zip with the text and the marked pages, in Downloads, where it can also be found later. */
private fun save(context: Context, recorder: Recorder, text: String, done: (Uri) -> Unit) {
    val app = context.applicationContext
    val name = "TestLab-${BuildConfig.LAB_BUILD}-" + SimpleDateFormat("MMdd-HHmm", Locale.ROOT).format(Date()) + ".zip"
    val main = android.os.Handler(android.os.Looper.getMainLooper())
    thread(name = "test-lab-kayit") {
        val uri = runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "application/zip")
            }
            val target = checkNotNull(app.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
            ZipOutputStream(checkNotNull(app.contentResolver.openOutputStream(target))).use { zip ->
                zip.putNextEntry(ZipEntry("rapor.txt"))
                zip.write(text.toByteArray())
                zip.closeEntry()
                for (picture in recorder.pictures()) {
                    zip.putNextEntry(ZipEntry(picture.name))
                    picture.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            target
        }.getOrNull()
        main.post { if (uri != null) done(uri) else Toast.makeText(app, "Rapor kaydedilemedi, özeti kopyala", Toast.LENGTH_LONG).show() }
    }
}

private fun share(context: Context, uri: Uri) {
    val send = Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    runCatching { context.startActivity(Intent.createChooser(send, "Raporu gönder")) }
}
