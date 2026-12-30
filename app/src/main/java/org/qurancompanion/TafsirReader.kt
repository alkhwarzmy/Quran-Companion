package org.qurancompanion

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun TafsirReader(content: PracticeContent, initial: VerseRange, close: () -> Unit) {
    var surah by rememberSaveable { mutableIntStateOf(initial.surah) }
    var number by rememberSaveable { mutableIntStateOf(initial.first) }
    var font by rememberSaveable { mutableIntStateOf(20) }
    val uri = LocalUriHandler.current
    val location = VerseRange(number, surah = surah)
    val previous = content.adjacent(location, false)
    val next = content.adjacent(location, true)
    fun move(to: VerseRange?) {
        if (to == null) return
        surah = to.surah
        number = to.first
    }

    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = close) { Text("إغلاق") }
                    TextButton(onClick = { font -= 2 }, enabled = font > 16) { Text("تصغير") }
                    TextButton(onClick = { font += 2 }, enabled = font < 32) { Text("تكبير") }
                }
                Text("تفسير سورة ${content.name(surah)} · الآية ${arabicDigits(number)}",
                    style = MaterialTheme.typography.titleLarge)
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                key(location) {
                    var retry by remember { mutableIntStateOf(0) }
                    val text by produceState<String?>(null, retry) {
                        value = null
                        value = try {
                            withContext(Dispatchers.IO) { content.tafsir(location.surah, location.first) }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            ""
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Card(Modifier.fillMaxWidth()) {
                            Text(content.verse(surah, number), Modifier.fillMaxWidth().padding(16.dp),
                                textAlign = TextAlign.Center, fontSize = (font + 4).sp, lineHeight = (font * 2).sp)
                        }
                        Text("الجامع الوجيز في تفسير آي الكتاب العزيز",
                            color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                        Text("الشيخ الدكتور أيمن فاتح آل عامر", style = MaterialTheme.typography.bodyMedium)
                        when (val body = text) {
                            null -> CircularProgressIndicator()
                            "" -> TextButton(onClick = { retry++ }) { Text("تعذّر فتح التفسير. أعد المحاولة") }
                            else -> SelectionContainer {
                                Text(body, fontSize = font.sp, lineHeight = (font * 1.85f).sp)
                            }
                        }
                        TextButton(onClick = {
                            runCatching { uri.openUri("https://creativecommons.org/licenses/by-nd/4.0/") }
                        }) { Text("نص التفسير دون تعديل · CC BY-ND 4.0") }
                    }
                }
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { move(previous) }, enabled = previous != null) { Text("الآية السابقة") }
                    TextButton(onClick = { move(next) }, enabled = next != null) { Text("الآية التالية") }
                }
            }
        }
    }
}

@Composable
internal fun TafsirButton(number: Int, open: () -> Unit) {
    TextButton(onClick = open, modifier = Modifier.fillMaxWidth().semantics {
        contentDescription = "تفسير الآية ${arabicDigits(number)}"
    }) { Text("تفسير الآية ${arabicDigits(number)}") }
}
