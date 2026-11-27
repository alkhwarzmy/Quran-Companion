package org.qurancompanion

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Context.progressStore by preferencesDataStore("practice_progress")
private val lastVerse = intPreferencesKey("last_verse")
private val attemptCount = intPreferencesKey("attempt_count")
private val progressWriteScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

private val verses = listOf(
    "قُلْ هُوَ ٱللَّهُ أَحَدٌ",
    "ٱللَّهُ ٱلصَّمَدُ",
    "لَمْ يَلِدْ وَلَمْ يُولَدْ",
    "وَلَمْ يَكُن لَّهُۥ كُفُوًا أَحَدٌۢ",
)
private val verseNumbers = listOf("١", "٢", "٣", "٤")
private data class Progress(val verse: Int = 1, val attempts: Int = 0)
private enum class Playback { Idle, Reference, Attempt }

class MainActivity : ComponentActivity() {
    private lateinit var audio: PracticeAudio
    private var recording by mutableStateOf(false)
    private var playback by mutableStateOf(Playback.Idle)
    private var status by mutableStateOf("")
    private var recordingRevision by mutableIntStateOf(0)
    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) beginRecording()
        else status = "يمكنك متابعة الحفظ والاستماع. يلزم إذن الميكروفون للتسجيل."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        audio = PracticeAudio(applicationContext)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(
                    colorScheme = lightColorScheme(
                        primary = Color(0xFF245B4A),
                        surface = Color(0xFFF9F8F2),
                        surfaceContainerHighest = Color(0xFFEAEDE3),
                    ),
                ) { PracticeScreen() }
            }
        }
    }

    override fun onStop() {
        stopPlayback()
        if (recording) cancelRecording("أُلغي التسجيل عند مغادرة الشاشة.")
        super.onStop()
    }

    private fun cancelRecording(message: String = "أُلغي التسجيل.") {
        audio.discardRecording()
        recording = false
        status = message
    }

    private fun stopPlayback() {
        audio.stopPlayback()
        playback = Playback.Idle
    }

    private fun beginRecording() {
        if (recording) return
        stopPlayback()
        try {
            audio.startRecording {
                recording = false
                status = "تعذّر التسجيل. أعد المحاولة."
            }
            recording = true
            status = "التسجيل جارٍ"
        } catch (_: Exception) {
            status = "تعذّر تشغيل الميكروفون. أعد المحاولة."
        }
    }

    private fun finishRecording(verse: Int) {
        val saved = audio.finishRecording(verse)
        recording = false
        if (saved) {
            recordingRevision++
            saveProgress(verse, countAttempt = true)
            status = "حُفظ تسجيلك على هذا الجهاز."
        } else {
            status = "تعذّر حفظ التسجيل. جرّب تسجيل مقطع أطول."
        }
    }

    private fun saveProgress(verse: Int, countAttempt: Boolean = false) {
        val store = applicationContext.progressStore
        progressWriteScope.launch {
            try {
                store.edit {
                    it[lastVerse] = verse
                    if (countAttempt) it[attemptCount] = (it[attemptCount] ?: 0) + 1
                }
            } catch (_: IOException) {
                status = "تعذّر حفظ التقدّم على الجهاز."
            }
        }
    }

    private fun togglePlayback(kind: Playback, verse: Int, repeat: Boolean = false) {
        if (playback == kind) {
            stopPlayback()
            return
        }
        playback = kind
        status = ""
        val ended: () -> Unit = { playback = Playback.Idle }
        val failed: () -> Unit = {
            playback = Playback.Idle
            status = "تعذّر تشغيل المقطع."
        }
        try {
            if (kind == Playback.Reference) audio.playReference(verse, repeat, ended, failed)
            else audio.playAttempt(verse, ended, failed)
        } catch (_: Exception) {
            failed()
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun PracticeScreen() {
        val progressFlow = remember {
            progressStore.data.map { Progress((it[lastVerse] ?: 1).coerceIn(1, verses.size), it[attemptCount] ?: 0) }
                .catch {
                    if (it !is IOException) throw it
                    status = "تعذّر قراءة التقدّم المحفوظ."
                    emit(Progress())
                }
        }
        val progress by progressFlow.collectAsState(initial = null)
        var selected by rememberSaveable { mutableIntStateOf(0) }
        val verse = if (selected == 0) progress?.verse ?: 1 else selected
        var hidden by rememberSaveable { mutableStateOf(false) }
        var repeat by rememberSaveable { mutableStateOf(false) }
        val reference = remember(verse) { audio.referenceScope(verse) }
        val hasAttempt = remember(verse, recordingRevision) { audio.hasAttempt(verse) }
        val arabicNumbers = remember { NumberFormat.getIntegerInstance(Locale.forLanguageTag("ar-u-nu-arab")) }

        Scaffold(topBar = { CenterAlignedTopAppBar(title = { Text("رفيق القرآن") }) }) { padding ->
            if (progress == null && selected == 0) {
                Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.semantics { contentDescription = "جارٍ تحميل التقدّم" })
                }
                return@Scaffold
            }
            Column(
                Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("سورة الإخلاص", style = MaterialTheme.typography.headlineMedium)
                Text("تدرّب على الحفظ", style = MaterialTheme.typography.bodyLarge)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    verseNumbers.forEachIndexed { index, number ->
                        FilterChip(
                            selected = verse == index + 1,
                            onClick = {
                                stopPlayback()
                                selected = index + 1
                                status = ""
                                saveProgress(selected)
                            },
                            enabled = !recording,
                            label = {
                                Text(number, Modifier.clearAndSetSemantics { contentDescription = "الآية $number" })
                            },
                        )
                    }
                }
                Card(Modifier.fillMaxWidth()) {
                    Text(
                        if (hidden) "الآية مخفية" else verses[verse - 1],
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 30.dp),
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                    )
                }
                OutlinedButton(onClick = { hidden = !hidden }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (hidden) "إظهار الآية" else "إخفاء الآية")
                }
                if (reference != null) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                            value = repeat,
                            enabled = !recording,
                            role = Role.Checkbox,
                            onValueChange = {
                                stopPlayback()
                                repeat = it
                            },
                        ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = repeat, onCheckedChange = null, enabled = !recording)
                        Text("تكرار $reference")
                    }
                    OutlinedButton(
                        onClick = { togglePlayback(Playback.Reference, verse, repeat) },
                        enabled = !recording,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (playback == Playback.Reference) "إيقاف التلاوة المرجعية" else "استمع إلى $reference") }
                } else {
                    Text("الصوت المرجعي غير مضمّن لهذه الآية.")
                }
                Button(
                    onClick = {
                        if (recording) finishRecording(verse)
                        else {
                            selected = verse
                            if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO)
                                == PackageManager.PERMISSION_GRANTED
                            ) beginRecording()
                            else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (recording) "إنهاء التسجيل وحفظه" else "سجّل تلاوتك") }
                if (recording) {
                    TextButton(onClick = { cancelRecording() }, modifier = Modifier.fillMaxWidth()) {
                        Text("إلغاء التسجيل")
                    }
                }
                if (hasAttempt) {
                    OutlinedButton(
                        onClick = { togglePlayback(Playback.Attempt, verse) },
                        enabled = !recording,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (playback == Playback.Attempt) "إيقاف تشغيل التسجيل" else "استمع إلى تسجيلك") }
                    TextButton(
                        enabled = !recording,
                        onClick = {
                            stopPlayback()
                            if (audio.deleteAttempt(verse)) {
                                recordingRevision++
                                status = "حُذف التسجيل."
                            } else status = "تعذّر حذف التسجيل."
                        },
                    ) { Text("حذف التسجيل") }
                }
                if (status.isNotEmpty()) {
                    Text(status, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                HorizontalDivider()
                Text("تقدمي", style = MaterialTheme.typography.titleLarge)
                progress?.let {
                    Text("المحاولات المسجّلة: ${arabicNumbers.format(it.attempts)}")
                    Text("آخر آية: ${verseNumbers[it.verse - 1]}")
                    TextButton(
                        enabled = !recording,
                        onClick = {
                            stopPlayback()
                            selected = it.verse
                            hidden = true
                            status = ""
                        },
                    ) { Text("راجع آخر آية") }
                }
                Text(
                    "النص المرجعي: Quran.com",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
