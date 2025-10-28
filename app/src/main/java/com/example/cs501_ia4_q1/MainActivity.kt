package com.example.cs501_ia4_q1

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {

    private val vm: LifeTrackerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Record onCreate explicitly (Compose observer might attach after this fires)
        vm.record(Lifecycle.Event.ON_CREATE)

        setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                LifeTrackerApp(vm = vm)
            }
        }
    }
}

/* ------------------------------ ViewModel ------------------------------ */

data class LifeEventLog(
    val id: Long,
    val event: Lifecycle.Event,
    val timestamp: Long,
)

class LifeTrackerViewModel : ViewModel() {
    private val _logs = MutableStateFlow<List<LifeEventLog>>(emptyList())
    val logs: StateFlow<List<LifeEventLog>> = _logs

    private val _snackbarEnabled = MutableStateFlow(true)
    val snackbarEnabled: StateFlow<Boolean> = _snackbarEnabled

    private val _currentEvent = MutableStateFlow(Lifecycle.Event.ON_CREATE)
    val currentEvent: StateFlow<Lifecycle.Event> = _currentEvent

    fun setSnackbarEnabled(enabled: Boolean) { _snackbarEnabled.value = enabled }

    fun record(event: Lifecycle.Event) {
        val now = System.currentTimeMillis()
        _currentEvent.value = event
        _logs.value = _logs.value + LifeEventLog(
            id = now,
            event = event,
            timestamp = now,
        )
    }

    fun clear() { _logs.value = emptyList() }
}

/* ------------------------------ UI ------------------------------ */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifeTrackerApp(vm: LifeTrackerViewModel) {
    val logs by vm.logs.collectAsState()
    val current by vm.currentEvent.collectAsState()
    val snackbarEnabled by vm.snackbarEnabled.collectAsState()

    val snackHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Show a snackbar on every lifecycle transition if enabled
    LaunchedEffect(logs.size, snackbarEnabled) {
        val latest = logs.lastOrNull() ?: return@LaunchedEffect
        if (snackbarEnabled) {
            snackHost.showSnackbar("Lifecycle: ${latest.event.name}")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("LifeTracker") },
                actions = {
                    SettingsAction(
                        enabled = snackbarEnabled,
                        onToggle = vm::setSnackbarEnabled,
                        onClear = vm::clear
                    )
                }
            )
        },
        snackbarHost = { SnackbarHost(snackHost) }
    ) { inner ->
        Column(
            modifier = Modifier
                .padding(inner)
                .fillMaxSize()
        ) {
            CurrentStateBanner(current)
            EventList(logs)
            LifecycleBinder(vm) // attaches the observer
        }
    }
}

@Composable
private fun CurrentStateBanner(current: Lifecycle.Event) {
    val (label, color) = eventLabelColor(current)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.18f))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Current: $label",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
    }
}

@Composable
private fun EventList(logs: List<LifeEventLog>) {
    val formatter = remember {
        DateTimeFormatter.ofPattern("HH:mm:ss.SSS").withZone(ZoneId.systemDefault())
    }
    // Show newest at the top
    val items = remember(logs) { logs.asReversed() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(items, key = { _, it -> it.id }) { index, item ->
            val (label, color) = eventLabelColor(item.event)
            EventRow(
                index = index,
                label = label,
                timeText = formatter.format(Instant.ofEpochMilli(item.timestamp)),
                color = color
            )
        }
    }
}

@Composable
private fun EventRow(index: Int, label: String, timeText: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "$label",
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = timeText,
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "#${index + 1}",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
        )
    }
}

/* ------------------------------ Settings ------------------------------ */

@Composable
private fun SettingsAction(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onClear: () -> Unit
) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(Icons.Default.Settings, contentDescription = "Settings")
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Show snackbar on lifecycle transition")
                        Switch(checked = enabled, onCheckedChange = onToggle)
                    }
                    TextButton(onClick = onClear) { Text("Clear logs") }
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text("Close") }
            }
        )
    }
}

/* ------------------------------ Lifecycle binding ------------------------------ */

@Composable
private fun LifecycleBinder(vm: LifeTrackerViewModel) {
    val owner = LocalLifecycleOwner.current
    // Keep latest reference to vm in the observer
    val currentVm by rememberUpdatedState(vm)

    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            currentVm.record(event)
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            // Note: ON_DESTROY will be delivered automatically to observer when owner is destroyed.
        }
    }
}

/* ------------------------------ Helpers ------------------------------ */

@Composable
private fun eventLabelColor(event: Lifecycle.Event): Pair<String, androidx.compose.ui.graphics.Color> {
    val label = when (event) {
        Lifecycle.Event.ON_CREATE -> "onCreate"
        Lifecycle.Event.ON_START -> "onStart"
        Lifecycle.Event.ON_RESUME -> "onResume"
        Lifecycle.Event.ON_PAUSE -> "onPause"
        Lifecycle.Event.ON_STOP -> "onStop"
        Lifecycle.Event.ON_DESTROY -> "onDestroy"
        Lifecycle.Event.ON_ANY -> "onAny"
    }
    val color = when (event) {
        Lifecycle.Event.ON_CREATE -> MaterialTheme.colorScheme.primary
        Lifecycle.Event.ON_START -> MaterialTheme.colorScheme.tertiary
        Lifecycle.Event.ON_RESUME -> MaterialTheme.colorScheme.secondary
        Lifecycle.Event.ON_PAUSE -> MaterialTheme.colorScheme.secondaryContainer
        Lifecycle.Event.ON_STOP -> MaterialTheme.colorScheme.errorContainer
        Lifecycle.Event.ON_DESTROY -> MaterialTheme.colorScheme.error
        Lifecycle.Event.ON_ANY -> MaterialTheme.colorScheme.outline
    }
    return label to color
}
