package ai.recallai

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ai.recallai.benchmark.StatEntry
import ai.recallai.ui.SummarySection

private data class NavTab(val label: String, val icon: String)

private val NAV_TABS = listOf(
    NavTab("Setup", "⚙"),
    NavTab("Record", "🎙"),
    NavTab("Memories", "📋"),
    NavTab("Ask Neo", "✨"),
)

class MainActivity : ComponentActivity() {
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        permissionLauncher.launch(
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS),
        )
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                RecallApp(viewModel = viewModel())
            }
        }
    }
}

@Composable
fun RecallApp(viewModel: RecallViewModel) {
    var tab by remember { mutableIntStateOf(0) }
    val modelsReady by viewModel.modelsReady.collectAsState()
    val progress by viewModel.downloadProgress.collectAsState()
    val status by viewModel.status.collectAsState()
    val memories by viewModel.memories.collectAsState()
    val memoryDetail by viewModel.memoryDetail.collectAsState()
    val answer by viewModel.askAnswer.collectAsState()
    val sources by viewModel.askSources.collectAsState()
    val isAsking by viewModel.isAsking.collectAsState()
    val pendingAskQuery by viewModel.pendingAskQuery.collectAsState()
    val summarizing by viewModel.isSummarizing.collectAsState()
    val stats by viewModel.stats.collectAsState()
    val openMemoriesTab by viewModel.openMemoriesTab.collectAsState()

    LaunchedEffect(pendingAskQuery) {
        if (pendingAskQuery.isNotBlank()) {
            tab = 3
        }
    }

    LaunchedEffect(openMemoriesTab) {
        if (openMemoriesTab) {
            tab = 2
            viewModel.consumeOpenMemoriesTab()
        }
    }

    Scaffold(
        containerColor = Color(0xFF0F0A1A),
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF1E1B4B)) {
                NAV_TABS.forEachIndexed { index, nav ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Text(nav.icon, style = MaterialTheme.typography.titleMedium) },
                        label = { Text(nav.label, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .padding(horizontal = 16.dp)
                .fillMaxSize(),
        ) {
            Spacer(Modifier.height(8.dp))
            Text("RecallAI", style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Text("On-device memory · airplane mode ready", color = Color(0xFF94A3B8))
            if (status.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(status, color = Color(0xFF94A3B8), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(12.dp))

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> SetupScreen(modelsReady, progress, viewModel, stats)
                    1 -> RecordScreen(viewModel, modelsReady, status)
                    2 -> MemoriesScreen(
                        memories = memories,
                        detail = memoryDetail,
                        vm = viewModel,
                        summarizing = summarizing,
                        onAskAboutMemory = {
                            viewModel.askAboutMemory(it)
                            tab = 3
                        },
                    )
                    3 -> AskScreen(
                        vm = viewModel,
                        ready = modelsReady,
                        memoryCount = memories.size,
                        answer = answer,
                        sources = sources,
                        isAsking = isAsking,
                        pendingQuery = pendingAskQuery,
                        onPendingConsumed = { viewModel.consumePendingAskQuery() },
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupScreen(
    ready: Boolean,
    progress: Float,
    vm: RecallViewModel,
    stats: List<StatEntry>,
) {
    var wifiOnly by remember { mutableStateOf(false) }
    val freeGb = vm.freeStorageBytes() / (1024.0 * 1024.0 * 1024.0)
    Column(
        Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            if (ready) "Whisper + MiniLM ready (~600MB)" else "Download STT + embedding models first (~2GB total with LEAP)",
            color = Color.White,
        )
        Text("Free storage: ${"%.1f".format(freeGb)} GB", color = Color(0xFF64748B), style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Checkbox(checked = wifiOnly, onCheckedChange = { wifiOnly = it })
            Text("Wi‑Fi only downloads", color = Color(0xFF94A3B8))
        }
        if (!ready) {
            LinearProgressIndicator(progress, Modifier.fillMaxWidth())
            Button(
                onClick = { vm.downloadModels(wifiOnly) },
                enabled = freeGb > 2.5,
            ) { Text("Download models") }
            if (freeGb <= 2.5) {
                Text("Need ~2.5GB free for core models + LEAP cache", color = Color(0xFFF87171), style = MaterialTheme.typography.bodySmall)
            }
        }
        Button(onClick = { vm.runWhisperGateTest() }) { Text("Whisper gate test (jfk.wav → logcat)") }
        Button(onClick = { vm.emitTestMetric() }) { Text("Test metrics (Logcat + stats below)") }
        Text(
            "Tap Ask Neo in the bottom bar to query your memories. LEAP (~1GB) downloads on first ask.",
            color = Color(0xFF64748B),
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(8.dp))
        StatsPanel(stats, onClear = { vm.clearStats() }, vm = vm)
    }
}

@Composable
private fun StatsPanel(stats: List<StatEntry>, onClear: () -> Unit, vm: RecallViewModel) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1B4B)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Text("Performance stats", color = Color(0xFFC4B5FD), style = MaterialTheme.typography.titleSmall)
                if (stats.isNotEmpty()) {
                    Button(onClick = onClear) { Text("Clear") }
                }
            }
            Text(
                "Timings from record, ingest, search, and Ask Neo appear here after you use the app.",
                color = Color(0xFF64748B),
                style = MaterialTheme.typography.bodySmall,
            )
            if (stats.isEmpty()) {
                Text(
                    "No metrics yet. Tap “Test metrics” above, or Record → ingest.",
                    color = Color(0xFF94A3B8),
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                stats.take(12).forEach { entry ->
                    Text(
                        "${entry.formattedTime()} · ${entry.label}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(entry.detail, color = Color(0xFF94A3B8), style = MaterialTheme.typography.bodySmall)
                }
            }
            Text(
                "Logcat: app = ai.recallai → search box type RecallAI (not RecallAI-Bench)",
                color = Color(0xFF64748B),
                style = MaterialTheme.typography.labelSmall,
            )
            Text(
                "File: ${vm.metricsFilePath()}",
                color = Color(0xFF64748B),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun RecordScreen(vm: RecallViewModel, ready: Boolean, status: String) {
    val recording by vm.isRecording.collectAsState()
    val ingesting by vm.isIngesting.collectAsState()
    val stats by vm.stats.collectAsState()
    val recentTimings = stats.filter { it.category == "timing" }.take(3)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Record up to 60 seconds, then ingest on device.", color = Color(0xFFCBD5E1))
        Text(
            "Optimized for your CPU: more threads, batched embeddings, NNAPI when available.",
            color = Color(0xFF64748B),
            style = MaterialTheme.typography.bodySmall,
        )
        if (ingesting) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(
                status.ifBlank { "Ingesting…" },
                color = Color(0xFFC4B5FD),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Button(onClick = { vm.startRecording() }, enabled = ready && !recording && !ingesting) {
            Text("Start recording")
        }
        Button(onClick = { vm.stopRecordingAndIngest() }, enabled = ready && recording && !ingesting) {
            Text(if (ingesting) "Ingesting…" else "Stop & ingest")
        }
        if (recentTimings.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text("Recent timings", color = Color(0xFFC4B5FD), style = MaterialTheme.typography.labelMedium)
            recentTimings.forEach { entry ->
                Text(
                    "${entry.label}: ${entry.detail}",
                    color = Color(0xFF94A3B8),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text(
                "Full metrics → Setup tab → Performance stats",
                color = Color(0xFF64748B),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoriesScreen(
    memories: List<MemoryUi>,
    detail: MemoryDetailUi?,
    vm: RecallViewModel,
    summarizing: Boolean,
    onAskAboutMemory: (String) -> Unit,
) {
    if (detail != null) {
        MemoryDetailScreen(detail, vm, summarizing, onAskAboutMemory)
        return
    }
    if (memories.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("No memories yet.", color = Color(0xFF94A3B8))
            Text(
                "Record something on the Record tab, then tap a memory here to read the transcript.",
                color = Color(0xFF64748B),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        return
    }
    Text(
        "Tap a memory for transcript & summary. Use Ask Neo (bottom bar) to query all memories.",
        color = Color(0xFF64748B),
        style = MaterialTheme.typography.bodySmall,
    )
    Spacer(Modifier.height(8.dp))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(memories) { m ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1B4B)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { vm.openMemoryDetail(m.id) },
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(m.title, color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Text(m.formattedDate, color = Color(0xFF64748B), style = MaterialTheme.typography.labelSmall)
                    if (m.transcriptPreview.isNotBlank()) {
                        Text(
                            m.transcriptPreview + if (m.transcriptPreview.length >= 160) "…" else "",
                            color = Color(0xFFCBD5E1),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (m.summaryPreview.isNotBlank()) {
                        Text("Summary: ${m.summaryPreview}", color = Color(0xFF94A3B8), style = MaterialTheme.typography.bodySmall)
                    } else if (m.hasAiSummary) {
                        Text("AI summary available — tap to read", color = Color(0xFF94A3B8), style = MaterialTheme.typography.bodySmall)
                    }
                    if (m.tags.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            m.tags.forEach { tag ->
                                Text("#$tag", color = Color(0xFFC4B5FD), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Text("${m.segmentCount} segment(s)", color = Color(0xFF64748B), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoryDetailScreen(
    detail: MemoryDetailUi,
    vm: RecallViewModel,
    summarizing: Boolean,
    onAskAboutMemory: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(onClick = { vm.closeMemoryDetail() }) { Text("← Back") }
        Text(detail.title, color = Color.White, style = MaterialTheme.typography.headlineSmall)
        Text(detail.formattedDate, color = Color(0xFF64748B), style = MaterialTheme.typography.bodySmall)
        Button(onClick = { onAskAboutMemory(detail.title) }) {
            Text("Ask Neo about this memory")
        }
        if (detail.tags.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                detail.tags.forEach { tag ->
                    Text("#$tag", color = Color(0xFFC4B5FD), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        if (!detail.hasLlmSummary) {
            Button(
                onClick = { vm.summarizeMemory(detail.id) },
                enabled = !summarizing,
            ) {
                Text(
                    if (summarizing) "Generating summary… stay on this screen"
                    else "Generate AI summary (Wi‑Fi, ~1GB first time)",
                )
            }
        }
        if (detail.summarySections.isNotEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF312E81)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AI Summary", color = Color(0xFFC4B5FD), style = MaterialTheme.typography.titleSmall)
                    detail.summarySections.forEach { section ->
                        SummarySectionView(section)
                    }
                }
            }
        } else if (!detail.summaryText.isNullOrBlank()) {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF312E81)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AI Summary", color = Color(0xFFC4B5FD), style = MaterialTheme.typography.titleSmall)
                    Text(detail.summaryText, color = Color(0xFFE2E8F0), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1B4B)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Transcript", color = Color(0xFFC4B5FD), style = MaterialTheme.typography.titleSmall)
                if (detail.segments.isEmpty()) {
                    Text("No transcript segments.", color = Color(0xFF94A3B8))
                } else {
                    detail.segments.forEach { seg ->
                        val time = formatMs(seg.startMs)
                        Text("[$time] ${seg.speaker}", color = Color(0xFF64748B), style = MaterialTheme.typography.labelSmall)
                        Text(seg.text, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummarySectionView(section: SummarySection) {
    Text(section.heading, color = Color.White, style = MaterialTheme.typography.titleSmall)
    section.paragraphs.forEach { p ->
        Text(p, color = Color(0xFFE2E8F0), style = MaterialTheme.typography.bodySmall)
    }
    section.items.forEach { item ->
        Text("• $item", color = Color(0xFFE2E8F0), style = MaterialTheme.typography.bodySmall)
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%d:%02d".format(min, sec)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AskScreen(
    vm: RecallViewModel,
    ready: Boolean,
    memoryCount: Int,
    answer: String,
    sources: List<String>,
    isAsking: Boolean,
    pendingQuery: String,
    onPendingConsumed: () -> Unit,
) {
    var query by remember { mutableStateOf("") }

    LaunchedEffect(pendingQuery) {
        if (pendingQuery.isNotBlank()) {
            query = pendingQuery
            onPendingConsumed()
        }
    }

    val examples = listOf(
        "What did I discuss about studies?",
        "Which recording mentions work or school?",
        "Summarize my most recent recording",
    )

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Ask Neo", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            when {
                !ready -> "Download core models on Setup first."
                memoryCount == 0 -> "Record at least one memory, then ask questions about it."
                else -> "Neo searches your ${memoryCount} memor${if (memoryCount == 1) "y" else "ies"} and answers using on-device AI."
            },
            color = Color(0xFF94A3B8),
            style = MaterialTheme.typography.bodySmall,
        )
        if (ready && memoryCount > 0) {
            Text("Try:", color = Color(0xFF64748B), style = MaterialTheme.typography.labelSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                examples.forEach { example ->
                    FilterChip(
                        selected = false,
                        onClick = { query = example },
                        label = { Text(example, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Your question") },
            placeholder = { Text("e.g. What did I say about recording?") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
        )
        Button(
            onClick = { vm.ask(query.trim()) },
            enabled = ready && memoryCount > 0 && query.isNotBlank() && !isAsking,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (isAsking) "Neo is thinking…" else "Ask Neo")
        }
        if (!ready) {
            Text("Go to Setup → Download models", color = Color(0xFFF87171), style = MaterialTheme.typography.bodySmall)
        }
        if (ready && memoryCount == 0) {
            Text("Go to Record → save a memory first", color = Color(0xFFF87171), style = MaterialTheme.typography.bodySmall)
        }
        if (isAsking) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("First ask downloads Neo (~1GB on Wi‑Fi). Keep app open.", color = Color(0xFF64748B), style = MaterialTheme.typography.bodySmall)
        }
        if (answer.isNotBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF312E81)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Answer", color = Color(0xFFC4B5FD), style = MaterialTheme.typography.titleSmall)
                    Text(answer, color = Color.White)
                }
            }
        }
        if (sources.isNotEmpty()) {
            Text("Sources", color = Color(0xFFC4B5FD), style = MaterialTheme.typography.titleSmall)
            sources.forEach { s ->
                Text("• $s", color = Color(0xFF94A3B8), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
