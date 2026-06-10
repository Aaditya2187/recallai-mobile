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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ai.recallai.benchmark.StatEntry
import ai.recallai.ui.SummarySection
import ai.recallai.ui.components.AppHeader
import ai.recallai.ui.components.EmptyState
import ai.recallai.ui.components.GlassCard
import ai.recallai.ui.components.IndeterminateProgressBar
import ai.recallai.ui.components.MetricRow
import ai.recallai.ui.components.PrimaryButton
import ai.recallai.ui.components.ReadyBadge
import ai.recallai.ui.components.RecallCheckboxRow
import ai.recallai.ui.components.RecallFilterChip
import ai.recallai.ui.components.RecallProgressBar
import ai.recallai.ui.components.RecallScreenBackground
import ai.recallai.ui.components.RecallTextField
import ai.recallai.ui.components.RecordOrb
import ai.recallai.ui.components.SecondaryButton
import ai.recallai.ui.components.SectionHeader
import ai.recallai.ui.components.TagChip
import ai.recallai.ui.components.TextActionButton
import ai.recallai.ui.theme.RecallColors
import ai.recallai.ui.theme.RecallTheme

private data class NavTab(val label: String, val icon: ImageVector)

private val NAV_TABS = listOf(
    NavTab("Setup", Icons.Default.Settings),
    NavTab("Record", Icons.Default.Mic),
    NavTab("Memories", Icons.AutoMirrored.Filled.List),
    NavTab("Ask Neo", Icons.Default.AutoAwesome),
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
            RecallTheme {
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

    RecallScreenBackground(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            bottomBar = {
                Surface(
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = RecallColors.NavBar.copy(alpha = 0.96f),
                    shadowElevation = 12.dp,
                    tonalElevation = 4.dp,
                ) {
                    NavigationBar(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent,
                        tonalElevation = 0.dp,
                    ) {
                        NAV_TABS.forEachIndexed { index, nav ->
                            NavigationBarItem(
                                selected = tab == index,
                                onClick = { tab = index },
                                icon = {
                                    Icon(
                                        nav.icon,
                                        contentDescription = nav.label,
                                        modifier = Modifier.size(22.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        nav.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = RecallColors.AccentBright,
                                    selectedTextColor = RecallColors.AccentBright,
                                    unselectedIconColor = RecallColors.TextDim,
                                    unselectedTextColor = RecallColors.TextDim,
                                    indicatorColor = RecallColors.AccentGlow.copy(alpha = 0.55f),
                                ),
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Column(
                Modifier
                    .padding(padding)
                    .padding(horizontal = 20.dp)
                    .fillMaxSize(),
            ) {
                Spacer(Modifier.height(12.dp))
                AppHeader(status = status)
                Spacer(Modifier.height(16.dp))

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
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        GlassCard {
            SectionHeader(
                title = "Model setup",
                subtitle = "Download on-device AI models for speech and search",
            )
            Spacer(Modifier.height(12.dp))
            ReadyBadge(
                ready = ready,
                readyText = "Whisper + MiniLM ready",
                pendingText = "Models not downloaded yet",
            )
            Spacer(Modifier.height(10.dp))
            Text(
                if (ready) "Core models installed (~600MB)" else "STT + embeddings first (~600MB); LEAP adds ~1GB on first Ask Neo",
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Free storage: ${"%.1f".format(freeGb)} GB",
                style = MaterialTheme.typography.labelSmall,
            )
            Spacer(Modifier.height(10.dp))
            RecallCheckboxRow(
                checked = wifiOnly,
                onCheckedChange = { wifiOnly = it },
                label = "Wi‑Fi only downloads",
            )
            if (!ready) {
                Spacer(Modifier.height(12.dp))
                RecallProgressBar(progress)
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    text = "Download models",
                    onClick = { vm.downloadModels(wifiOnly) },
                    enabled = freeGb > 2.5,
                    icon = Icons.Default.Download,
                )
                if (freeGb <= 2.5) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Need ~2.5GB free for core models + LEAP cache",
                        style = MaterialTheme.typography.bodySmall,
                        color = RecallColors.Error,
                    )
                }
            }
        }

        GlassCard {
            SectionHeader(title = "Diagnostics", subtitle = "Verify speech-to-text and metrics")
            Spacer(Modifier.height(12.dp))
            SecondaryButton(
                text = "Whisper gate test",
                onClick = { vm.runWhisperGateTest() },
                icon = Icons.Default.PlayArrow,
            )
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = "Test metrics",
                onClick = { vm.emitTestMetric() },
                icon = Icons.Default.Science,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "LEAP (~1GB) downloads on first Ask Neo. Use the Ask Neo tab after recording.",
                style = MaterialTheme.typography.bodySmall,
            )
        }

        StatsPanel(stats, onClear = { vm.clearStats() }, vm = vm)
    }
}

@Composable
private fun StatsPanel(stats: List<StatEntry>, onClear: () -> Unit, vm: RecallViewModel) {
    GlassCard(highlight = true) {
        SectionHeader(
            title = "Performance stats",
            subtitle = "Timings from record, ingest, search, and Ask Neo",
            action = {
                if (stats.isNotEmpty()) {
                    TextActionButton(text = "Clear", onClick = onClear)
                }
            },
        )
        Spacer(Modifier.height(10.dp))
        if (stats.isEmpty()) {
            Text(
                "No metrics yet. Tap “Test metrics” above, or Record → ingest.",
                style = MaterialTheme.typography.bodySmall,
            )
        } else {
            stats.take(12).forEach { entry ->
                MetricRow(
                    label = entry.label,
                    detail = entry.detail,
                    timestamp = entry.formattedTime(),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Logcat: filter ai.recallai → search RecallAI",
            style = MaterialTheme.typography.labelSmall,
        )
        Text(
            "File: ${vm.metricsFilePath()}",
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun RecordScreen(vm: RecallViewModel, ready: Boolean, status: String) {
    val recording by vm.isRecording.collectAsState()
    val ingesting by vm.isIngesting.collectAsState()
    val stats by vm.stats.collectAsState()
    val recentTimings = stats.filter { it.category == "timing" }.take(3)

    Column(
        Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassCard {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                SectionHeader(
                    title = "Voice capture",
                    subtitle = "Record up to 60 seconds, then ingest on device",
                )
                Spacer(Modifier.height(16.dp))
                RecordOrb(recording = recording, ingesting = ingesting)
                Spacer(Modifier.height(12.dp))
                Text(
                    when {
                        ingesting -> status.ifBlank { "Transcribing and indexing…" }
                        recording -> "Listening — tap Stop when finished"
                        else -> "Tap Start to begin recording"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (recording) RecallColors.AccentBright else RecallColors.TextSecondary,
                )
                if (ingesting) {
                    Spacer(Modifier.height(12.dp))
                    IndeterminateProgressBar()
                }
            }
        }

        PrimaryButton(
            text = if (recording) "Recording…" else "Start recording",
            onClick = { vm.startRecording() },
            enabled = ready && !recording && !ingesting,
            icon = Icons.Default.Mic,
        )
        SecondaryButton(
            text = if (ingesting) "Ingesting…" else "Stop & ingest",
            onClick = { vm.stopRecordingAndIngest() },
            enabled = ready && recording && !ingesting,
            icon = Icons.Default.Stop,
        )

        if (recentTimings.isNotEmpty()) {
            GlassCard {
                Text("Recent timings", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                recentTimings.forEach { entry ->
                    MetricRow(label = entry.label, detail = entry.detail)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Full metrics → Setup → Performance stats",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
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
        EmptyState(
            title = "No memories yet",
            body = "Record something on the Record tab, then tap a memory here to read the transcript.",
        )
        return
    }
    Column {
        Text(
            "${memories.size} memor${if (memories.size == 1) "y" else "ies"} · tap for transcript & summary",
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(memories) { m ->
                MemoryListCard(m = m, onClick = { vm.openMemoryDetail(m.id) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoryListCard(m: MemoryUi, onClick: () -> Unit) {
    GlassCard(
        modifier = Modifier.clickable(onClick = onClick),
        highlight = m.hasAiSummary,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    m.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(m.formattedDate, style = MaterialTheme.typography.labelSmall)
            }
            if (m.hasAiSummary) {
                TagChip(text = "AI")
            }
        }
        if (m.transcriptPreview.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                m.transcriptPreview + if (m.transcriptPreview.length >= 160) "…" else "",
                style = MaterialTheme.typography.bodySmall,
                color = RecallColors.TextSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (m.summaryPreview.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                m.summaryPreview,
                style = MaterialTheme.typography.bodySmall,
                color = RecallColors.AccentBright.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        } else if (m.hasAiSummary) {
            Spacer(Modifier.height(6.dp))
            Text("AI summary available", style = MaterialTheme.typography.labelSmall, color = RecallColors.AccentBright)
        }
        if (m.tags.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                m.tags.forEach { tag -> TagChip(text = "#$tag") }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "${m.segmentCount} segment${if (m.segmentCount == 1) "" else "s"}",
            style = MaterialTheme.typography.labelSmall,
        )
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
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SecondaryButton(
            text = "Back to memories",
            onClick = { vm.closeMemoryDetail() },
            icon = Icons.AutoMirrored.Filled.ArrowBack,
        )

        GlassCard(highlight = true) {
            Text(detail.title, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text(detail.formattedDate, style = MaterialTheme.typography.labelSmall)
            if (detail.tags.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    detail.tags.forEach { tag -> TagChip(text = "#$tag") }
                }
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = "Ask Neo about this memory",
                onClick = { onAskAboutMemory(detail.title) },
                icon = Icons.Default.AutoAwesome,
            )
        }

        if (!detail.hasLlmSummary) {
            SecondaryButton(
                text = if (summarizing) {
                    "Generating summary… stay on this screen"
                } else {
                    "Generate AI summary (Wi‑Fi, ~1GB first time)"
                },
                onClick = { vm.summarizeMemory(detail.id) },
                enabled = !summarizing,
                icon = Icons.Default.AutoAwesome,
            )
        }

        if (detail.summarySections.isNotEmpty()) {
            GlassCard(highlight = true) {
                Text("AI Summary", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                detail.summarySections.forEach { section ->
                    SummarySectionView(section)
                    Spacer(Modifier.height(6.dp))
                }
            }
        } else if (!detail.summaryText.isNullOrBlank()) {
            GlassCard(highlight = true) {
                Text("AI Summary", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Text(detail.summaryText, style = MaterialTheme.typography.bodyMedium)
            }
        }

        GlassCard {
            Text("Transcript", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            if (detail.segments.isEmpty()) {
                Text("No transcript segments.", style = MaterialTheme.typography.bodySmall)
            } else {
                detail.segments.forEach { seg ->
                    val time = formatMs(seg.startMs)
                    Text(
                        "[$time] ${seg.speaker}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RecallColors.AccentBright.copy(alpha = 0.8f),
                    )
                    Text(seg.text, style = MaterialTheme.typography.bodyMedium, color = RecallColors.TextPrimary)
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun SummarySectionView(section: SummarySection) {
    Text(section.heading, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    section.paragraphs.forEach { p ->
        Text(p, style = MaterialTheme.typography.bodySmall, color = RecallColors.TextSecondary)
    }
    section.items.forEach { item ->
        Text("• $item", style = MaterialTheme.typography.bodySmall, color = RecallColors.TextSecondary)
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
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        GlassCard(highlight = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = RecallColors.AccentBright,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.size(12.dp))
                Column {
                    Text("Ask Neo", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        when {
                            !ready -> "Download core models on Setup first."
                            memoryCount == 0 -> "Record at least one memory first."
                            else -> "Searches ${memoryCount} memor${if (memoryCount == 1) "y" else "ies"} with on-device AI."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        if (ready && memoryCount > 0) {
            Text("Try asking", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                examples.forEach { example ->
                    RecallFilterChip(label = example, onClick = { query = example })
                }
            }
        }

        RecallTextField(
            value = query,
            onValueChange = { query = it },
            label = "Your question",
            placeholder = "e.g. What did I say about recording?",
            minLines = 2,
        )

        PrimaryButton(
            text = if (isAsking) "Neo is thinking…" else "Ask Neo",
            onClick = { vm.ask(query.trim()) },
            enabled = ready && memoryCount > 0 && query.isNotBlank() && !isAsking,
            icon = Icons.Default.AutoAwesome,
        )

        if (!ready) {
            Text("Go to Setup → Download models", style = MaterialTheme.typography.bodySmall, color = RecallColors.Error)
        }
        if (ready && memoryCount == 0) {
            Text("Go to Record → save a memory first", style = MaterialTheme.typography.bodySmall, color = RecallColors.Error)
        }
        if (isAsking) {
            IndeterminateProgressBar()
            Text(
                "First ask downloads Neo (~1GB on Wi‑Fi). Keep app open.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (answer.isNotBlank()) {
            GlassCard(highlight = true) {
                Text("Answer", style = MaterialTheme.typography.titleSmall, color = RecallColors.AccentBright)
                Spacer(Modifier.height(8.dp))
                Text(answer, style = MaterialTheme.typography.bodyLarge, color = RecallColors.TextPrimary)
            }
        }
        if (sources.isNotEmpty()) {
            GlassCard {
                Text("Sources", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                sources.forEach { s ->
                    Text("• $s", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
