package org.qurancompanion

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextDecoration
import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val model: PracticeViewModel by viewModels()
    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) model.beginRecording() else model.permissionDenied()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = ocean) { PracticeScreen(model, state, ::requestRecording) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        model.refreshToday()
    }

    override fun onStop() {
        model.leaveScreen()
        super.onStop()
    }

    private fun requestRecording() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            model.beginRecording()
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PracticeScreen(model: PracticeViewModel, state: PracticeState, requestRecording: () -> Unit) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val notified = remember(state.recording) { mutableSetOf<Pair<VerseRange, Int>>() }
    androidx.compose.runtime.LaunchedEffect(state.log, state.recording) {
        if (state.recording && state.live) {
            var changed = false
            state.log.entries.forEach { (verse, findings) ->
                findings.forEach { if (notified.add(verse to it.word)) changed = true }
            }
            if (changed) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        }
    }
    var page by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(Section.Read) }
    val scroll = rememberScrollState()
    androidx.compose.runtime.LaunchedEffect(state.recording, state.automatic, page) {
        scroll.scrollTo(0)
    }
    Scaffold(
        topBar = { CenterAlignedTopAppBar(title = {
            Text("رفيق القرآن", color = ocean.primary, style = MaterialTheme.typography.titleLarge)
        }) },
        bottomBar = {
            if (state.initialized && !state.automatic && !state.recording) {
                Sections(page) {
                    if (it != page) model.stopPlayback()
                    page = it
                }
            }
        }
    ) { padding ->
        if (!state.initialized) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                if (state.loading) {
                    CircularProgressIndicator(Modifier.semantics { contentDescription = "جارٍ تحميل التقدّم" })
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(state.message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        Button(onClick = model::retryLoad) { Text("أعد المحاولة") }
                    }
                }
            }
            return@Scaffold
        }

        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(scroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val editable = !state.recording && !state.writing
            if (state.automatic) {
                BlueBanner("متابعة تلقائية", "التعرّف على السورة والآية", R.drawable.mic)
                Text("ابدأ من أي موضع وواصل القراءة بين الآيات. قد يستغرق تحديد العبارات المتشابهة عدة كلمات.")
                Text("حتى دقيقتين دون حفظ الصوت • يعمل على الهاتف • النتائج تقريبية")
                Button(
                    onClick = if (state.recording) model::finishRecording else requestRecording,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (state.recording) "إنهاء المتابعة" else "ابدأ الاستماع") }
                if (state.message.isNotBlank()) {
                    Text(state.message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                if (state.recording) {
                    TextButton(onClick = { model.cancelRecording("أُلغيت المتابعة.") }) { Text("إلغاء") }
                } else {
                    OutlinedButton(onClick = model::toggleAutomatic) { Text("العودة إلى التدريب") }
                }
                if (state.recording) ReviewFeedback(model.content, state)
                state.located?.let { verse ->
                    Text("سورة ${model.content.name(verse.surah)} · الآية ${arabicDigits(verse.first)}",
                        style = MaterialTheme.typography.titleLarge)
                    VerseCard(model.content, state.copy(range = verse, hidden = false))
                    if (!state.recording && !state.pending) {
                        Button(onClick = { model.toggleAutomatic(); model.select(verse); page = Section.Read }) {
                            Text("تدرّب على هذه الآية")
                        }
                    }
                }
                if (!state.recording) ReviewFeedback(model.content, state)
                return@Column
            }
            if (state.live && state.recording) {
                BlueBanner("متابعة التلاوة", "التسجيل جارٍ", R.drawable.mic)
                Button(onClick = model::finishRecording, modifier = Modifier.fillMaxWidth()) { Text("إنهاء التسجيل") }
                TextButton(onClick = { model.cancelRecording() }) { Text("إلغاء التسجيل") }
                Text(state.message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                val active = state.located ?: VerseRange(state.range.first, surah = state.range.surah)
                Text("سورة ${model.content.name(active.surah)} · الآية ${arabicDigits(active.first)}")
                ReviewFeedback(model.content, state)
                VerseCard(model.content, state.copy(range = active))
                return@Column
            }
            val range = state.range
            val s = range.surah
            val count = model.content.count(s)
            val name = "سورة ${model.content.name(s)}"
            val selection = verseLabel(range)
            if (state.message.isNotEmpty()) {
                Text(state.message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            if (page == Section.Review && !state.recording) {
                BlueBanner("المراجعة", "$name · $selection", page.icon)
                Panel {
                    Text("قيّم محاولتك", style = MaterialTheme.typography.titleLarge)
                    if (!state.memorized) {
                        OutlinedButton(onClick = model::addMemorized, enabled = editable, modifier = Modifier.fillMaxWidth()) {
                            Text("أضف المقطع إلى المحفوظ")
                        }
                    }
                    val rateEnabled = editable && !state.rated
                    OutlinedButton(
                        onClick = { model.rate(Rating.Recalled) }, enabled = rateEnabled, modifier = Modifier.fillMaxWidth(),
                    ) { Text("استظهرت المقطع") }
                    OutlinedButton(
                        onClick = { model.rate(Rating.RepeatToday) }, enabled = rateEnabled, modifier = Modifier.fillMaxWidth(),
                    ) { Text("أحتاج إلى مراجعته اليوم") }
                    if (state.rated) {
                        TextButton(onClick = model::tryAgain, enabled = editable) { Text("ابدأ محاولة جديدة") }
                    }

                }
                Panel {
                    ReviewList(state, editable) { item ->
                        model.select(item.range, review = true)
                        page = Section.Read
                    }
                    Text("التسجيلات المكتملة: ${arabicDigits(state.attempts)}")
                }
                return@Column
            }
            if (page == Section.Record || state.recording) {
                BlueBanner(if (state.recording) "التسجيل جارٍ" else "تسجيل التلاوة",
                    "$name · $selection", R.drawable.mic)
                Button(onClick = model::toggleAutomatic, enabled = editable, modifier = Modifier.fillMaxWidth()) {
                    Text("تعرّف تلقائي على السورة والآية")
                }
                Panel { AudioControls(model, state, requestRecording) }
                ReviewFeedback(model.content, state)
                VerseCard(model.content, state)
                return@Column
            }
            BlueBanner(name, "عدد الآيات ${arabicDigits(count)}  •  $selection", R.drawable.book)
            var expanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
            Panel {
                androidx.compose.material3.FilledTonalButton(
                    onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()
                ) { Text(if (expanded) "العودة إلى القراءة" else "اختيار السورة والآيات") }
                if (!expanded) return@Panel
                RangePicker("السورة", s, 1..114, editable,
                    format = { "${arabicDigits(it)} · ${model.content.name(it)}" }) {
                    if (it != s) model.select(VerseRange(1, surah = it))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        RangePicker("من الآية", range.first, 1..count, editable) {
                            model.select(VerseRange(it, surah = s))
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        RangePicker("إلى الآية", range.last, range.first..count, editable) {
                            model.select(range.copy(last = it))
                        }
                    }
                }
                TextButton(enabled = editable, onClick = { model.select(VerseRange(1, count, s)); expanded = false }) {
                    Text("قراءة السورة كاملة")
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(enabled = editable && (range.first > 1 || s > 1), onClick = {
                    model.select(if (range.first > 1) VerseRange(range.first - 1, surah = s)
                        else VerseRange(model.content.count(s - 1), surah = s - 1))
                }) { Text("الآية السابقة") }
                TextButton(enabled = editable && (range.last < count || s < 114), onClick = {
                    model.select(if (range.last < count) VerseRange(range.last + 1, surah = s)
                        else VerseRange(1, surah = s + 1))
                }) { Text("الآية التالية") }
            }
            VerseCard(model.content, state)
            OutlinedButton(onClick = model::toggleHidden, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.hidden) "إظهار النص" else "إخفاء النص")
            }
            if (state.hidden) {
                TextButton(onClick = model::toggleHint) {
                    Text(if (state.hint) "إخفاء التلميح" else "أظهر بداية المقطع")
                }
            }

            val uri = LocalUriHandler.current
            TextButton(onClick = { runCatching { uri.openUri("https://tanzil.net") } }) {
                Text(model.content.attribution, style = MaterialTheme.typography.bodySmall)
            }

        }
    }
}

@Composable
private fun RangePicker(
    label: String, selected: Int, numbers: IntRange, enabled: Boolean,
    format: (Int) -> String = { arabicDigits(it) }, onChoose: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Text("$label · ${format(selected)}")
    }
    if (open && enabled) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(label) },
            text = {
                LazyColumn(Modifier.heightIn(max = 400.dp), state = rememberLazyListState(selected - numbers.first)) {
                    items(numbers.count()) { index ->
                        val n = numbers.first + index
                        TextButton(onClick = { open = false; onChoose(n) }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (n == selected) "✓ ${format(n)}" else format(n))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("إغلاق") } },
        )
    }
}

@Composable
private fun VerseCard(content: PracticeContent, state: PracticeState) {
    Card(Modifier.fillMaxWidth(), colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.hidden) {
                Text("النص مخفي", Modifier.align(Alignment.CenterHorizontally))
                if (state.hint) {
                    Text(content.verse(state.range.surah, state.range.first).substringBefore(' '), Modifier.align(Alignment.CenterHorizontally))
                }
            } else {
                if (!state.live && state.range.first == 1 && content.opening(state.range.surah).isNotEmpty()) {
                    Text(content.opening(state.range.surah), Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                }
                var selected by androidx.compose.runtime.saveable.rememberSaveable(state.range) {
                    mutableStateOf<Int?>(null)
                }
                if (!state.recording) selected?.let { n ->
                    TafsirReader(content, VerseRange(n, surah = state.range.surah)) { selected = null }
                }
                state.range.verses.forEach { number ->
                    Text(
                        buildAnnotatedString {
                            val verse = content.verse(state.range.surah, number)
                            append(verse)
                            append(" ﴿${arabicDigits(number)}﴾")
                            val marked = state.log.entries[VerseRange(number, surah = state.range.surah)]
                            if (!marked.isNullOrEmpty()) {
                                Regex("\\S+").findAll(verse).forEachIndexed { index, match ->
                                    if (marked.any { it.word == index }) addStyle(
                                        SpanStyle(color = Color(0xFF9A301E), background = Color(0xFFFFE7CB),
                                            textDecoration = TextDecoration.Underline),
                                        match.range.first, match.range.last + 1,
                                    )
                                }
                            }
                        },
                        Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.headlineSmall, lineHeight = 46.sp,
                        textAlign = TextAlign.Center,
                    )
                    if (!state.recording) TafsirButton(number) { selected = number }
                }
            }
        }
    }
}

@Composable
private fun ReviewFeedback(content: PracticeContent, state: PracticeState) {
    if (state.log.entries.isEmpty()) return
    val count = state.log.entries.values.sumOf { findings -> findings.map { it.word }.distinct().size }
    Card(Modifier.fillMaxWidth(), colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("مواضع للمراجعة · ${arabicDigits(count)}", style = MaterialTheme.typography.titleMedium)
            if (state.hidden && !state.automatic) {
                Text("أظهر النص بعد التسميع للاطلاع على الكلمات.")
            } else {
                val rows = state.log.entries.flatMap { (verse, findings) ->
                    val words = content.verse(verse.surah, verse.first).split(Regex("\\s+"))
                    findings.groupBy { it.word }.toSortedMap().map { (index, changes) ->
                        val label = changes.map { it.kind.label }.distinct().joinToString("، ")
                        "${content.name(verse.surah)} ${arabicDigits(verse.first)} · ${words[index]} · $label"
                    }
                }
                val visible = if (state.recording) rows.takeLast(3) else rows
                visible.forEach { Text(it, color = Color(0xFF892D1A)) }
            }
        }
    }
}

@Composable
private fun AudioControls(model: PracticeViewModel, state: PracticeState, requestRecording: () -> Unit) {
    if (model.content.clips(state.range).isNotEmpty()) {
        FilterChip(
            selected = state.repeat,
            onClick = model::toggleRepeat,
            enabled = !state.recording,
            label = { Text("تكرار المقطع") },
        )
        PlaybackButton(model, state, Playback.Reference, "استمع إلى التلاوة المرجعية")
    } else {
        Text("الصوت المرجعي غير مضمّن لهذا المقطع.")
    }
    FilterChip(
        selected = state.live, enabled = !state.recording && !state.writing,
        onClick = model::toggleLive, label = { Text("كشف الفروق أثناء التسجيل") },
    )
    if (state.live) {
        Text("ابدأ من أول الآية المحددة. يُحلّل الصوت على الهاتف حتى دقيقتين، ويبقى التسجيل مؤقتًا حتى تختار الاحتفاظ به.")
        Text("الملاحظات تجريبية ولا تغني عن المعلّم.")
    }
    Button(
        onClick = if (state.recording) model::finishRecording else requestRecording,
        enabled = !state.writing,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(when {
        state.live && state.recording -> "إنهاء المتابعة"
        state.live -> "سجّل مع المتابعة"
        state.recording -> "إنهاء التسجيل"
        else -> "سجّل تلاوتك"
    }) }
    if (state.recording) {
        TextButton(onClick = { model.cancelRecording() }) { Text(if (state.live) "إلغاء المتابعة" else "إلغاء التسجيل") }
    } else {
        if (state.pending) {
            PlaybackButton(model, state, Playback.Pending, "استمع إلى المحاولة")
            OutlinedButton(onClick = model::keepRecording, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.saved) "استبدال التسجيل المحفوظ" else "احتفظ بالتسجيل")
            }
            TextButton(onClick = model::discardPending) { Text("حذف المحاولة المؤقتة") }
        }
        if (state.saved) {
            PlaybackButton(model, state, Playback.Saved, "استمع إلى التسجيل المحفوظ")
            TextButton(onClick = model::deleteSaved) { Text("حذف التسجيل المحفوظ") }
        }
    }
}

@Composable
private fun PlaybackButton(model: PracticeViewModel, state: PracticeState, target: Playback, label: String) {
    OutlinedButton(
        onClick = { model.togglePlayback(target) },
        enabled = !state.recording,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(if (state.playback == target) "إيقاف التشغيل" else label) }
}

@Composable
private fun ReviewList(state: PracticeState, enabled: Boolean, onReview: (ReviewItem) -> Unit) {
    Text("مراجعة اليوم", style = MaterialTheme.typography.titleLarge)
    if (state.due.isEmpty()) Text("لا توجد مقاطع مستحقة اليوم.")
    state.due.forEach { item ->
        OutlinedButton(onClick = { onReview(item) }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text("راجع ${rangeLabel(item.range)}")
        }
    }
    if (state.reviews.isNotEmpty()) {
        TextButton(onClick = { onReview(state.reviews.random()) }, enabled = enabled) {
            Text("اختبر مقطعًا من محفوظاتك")
        }
    }
    val upcoming = state.reviews.filter { it.dueDay > state.today }
    if (upcoming.isNotEmpty()) {
        Text("المراجعات القادمة", style = MaterialTheme.typography.titleMedium)
        upcoming.forEach { item ->
            Text("${rangeLabel(item.range)} · ${arabicDigits(LocalDate.ofEpochDay(item.dueDay))}")
        }
    }
}

private fun rangeLabel(range: VerseRange): String =
    "سورة ${arabicDigits(range.surah)} · " + verseLabel(range)

private fun verseLabel(range: VerseRange): String =
    if (range.first == range.last) "الآية ${arabicDigits(range.first)}"
    else "الآيات ${arabicDigits(range.first)}–${arabicDigits(range.last)}"

internal fun arabicDigits(value: Any): String = value.toString().map { character ->
    if (character in '0'..'9') '٠' + (character - '0') else character
}.joinToString("")
