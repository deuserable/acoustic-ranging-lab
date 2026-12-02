package cn.iot.acoustic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

internal enum class LinkState { OFFLINE, CONNECTING, CONNECTED }
internal enum class MeasurePhase { IDLE, STARTING, RUNNING, STOPPING }

internal enum class MeasureMode(val key: String, val title: String) {
    PILOT("pilot", "1 米 · 自动 10 轮"),
    RANGE("range", "连续测距"),
    TRACK("track", "快速追踪")
}

internal enum class MicSource(val key: String, val label: String) {
    AUTO("auto", "自动"),
    VOICE("voice", "语音识别"),
    RAW("raw", "原始输入"),
    MIC("mic", "普通麦克风")
}

internal data class TargetState(
    val host: String = "",
    val link: LinkState = LinkState.OFFLINE,
    val connectionIssue: String? = null,
    val source: MicSource = MicSource.AUTO,
    val phase: MeasurePhase = MeasurePhase.IDLE,
    val mode: MeasureMode? = null,
    val distance: Double? = null,
    val rate: Double? = null,
    val turn: Int = 0,
    val slot: Int = -1,
    val steps: List<Int> = emptyList(),
    val status: String = "",
    val lastIssue: String? = null
) {
    val canStart get() = link == LinkState.CONNECTED && phase == MeasurePhase.IDLE
    val canStop get() = link == LinkState.CONNECTED && (phase == MeasurePhase.STARTING || phase == MeasurePhase.RUNNING)
    val active get() = phase != MeasurePhase.IDLE
}

private val CanvasColor = Color(0xffedf2ef)
private val Paper = Color(0xffffffff)
private val Border = Color(0xffdce6df)
private val Ink = Color(0xff182b25)
private val Muted = Color(0xff51655c)
private val Green = Color(0xff236955)
private val Deep = Color(0xff17342d)
private val Mint = Color(0xffa1e2ca)
private val LightText = Color(0xfff5fffa)
private val LightMuted = Color(0xffa7c8ba)
private val DarkDivider = Color(0xff416359)
private val Cool = Color(0xffe4f2eb)
private val Warn = Color(0xfff0a98e)
private val Error = Color(0xff9c4133)
private val ErrorSurface = Color(0xfff9e9e3)
private val CardShape = RoundedCornerShape(20.dp)
private val ButtonShape = RoundedCornerShape(11.dp)

@Composable
internal fun RangingTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Green, onPrimary = Color.White, primaryContainer = Cool,
            onPrimaryContainer = Green, background = CanvasColor, onBackground = Ink,
            surface = Paper, onSurface = Ink, onSurfaceVariant = Muted, outline = Color(0xff83988d),
            outlineVariant = Border, error = Error, errorContainer = ErrorSurface
        ),
        content = content
    )
}

@Composable
internal fun TargetScreen(
    state: TargetState,
    onHost: (String) -> Unit,
    onConnection: () -> Unit,
    onSource: (MicSource) -> Unit,
    onStart: (MeasureMode) -> Unit,
    onStop: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasColor)
            .safeDrawingPadding()
            .imePadding()
    ) {
        val wide = maxWidth >= 670.dp
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 860.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (wide) 24.dp else 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            ScreenTitle()
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(1.22f), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                        MeasurementCard(state)
                        MeasureActions(state, onStart, onStop)
                    }
                    Column(Modifier.weight(1f)) {
                        ConnectionPanel(state, onHost, onConnection, onSource)
                    }
                }
            } else {
                ConnectionPanel(state, onHost, onConnection, onSource)
                MeasurementCard(state)
                MeasureActions(state, onStart, onStop)
            }
        }
    }
}

@Composable
private fun ScreenTitle() {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(43.dp).background(Deep, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(24.dp)) {
                val lengths = listOf(.31f, .68f, .96f, .61f, .28f)
                lengths.forEachIndexed { i, amount ->
                    val x = size.width * (.13f + i * .185f)
                    drawLine(
                        color = Mint,
                        start = Offset(x, size.height * (1f - amount) / 2f),
                        end = Offset(x, size.height * (1f + amount) / 2f),
                        strokeWidth = 2.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
        Column {
            Text("声波测距", fontSize = 23.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            Text("手机目标端", fontSize = 12.sp, color = Muted)
        }
    }
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, Border, CardShape),
        shape = CardShape,
        color = Paper,
        content = content
    )
}

@Composable
private fun ConnectionPanel(
    state: TargetState,
    onHost: (String) -> Unit,
    onConnection: () -> Unit,
    onSource: (MicSource) -> Unit
) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val toggle = {
        keyboard?.hide()
        focus.clearFocus()
        onConnection()
    }
    Panel {
        Column(Modifier.padding(horizontal = 15.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("连接电脑", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                val linked = state.link == LinkState.CONNECTED
                val badge = when (state.link) {
                    LinkState.CONNECTED -> "已连接"
                    LinkState.CONNECTING -> "正在连接"
                    LinkState.OFFLINE -> "未连接"
                }
                Row(
                    modifier = Modifier.background(if (linked) Cool else CanvasColor, CircleShape)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(5.dp).background(if (linked) Green else Muted, CircleShape))
                    Text(badge, color = if (linked) Green else Muted, fontSize = 11.sp)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.link == LinkState.CONNECTED) {
                    Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                        Text("电脑 IP", fontSize = 11.sp, color = Muted)
                        Text(state.host, fontSize = 16.sp, fontFamily = FontFamily.Monospace, color = Ink)
                    }
                } else {
                    OutlinedTextField(
                        value = state.host,
                        onValueChange = onHost,
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        enabled = state.link == LinkState.OFFLINE,
                        isError = state.connectionIssue != null,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace, fontSize = 15.sp),
                        label = { Text("电脑 IP") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { toggle() }),
                        shape = ButtonShape
                    )
                }
                val button = when (state.link) {
                    LinkState.CONNECTED -> "断开"
                    LinkState.CONNECTING -> "取消"
                    LinkState.OFFLINE -> "连接"
                }
                OutlinedButton(onClick = toggle, shape = ButtonShape) { Text(button) }
            }
            if (state.connectionIssue != null) {
                Text(state.connectionIssue, fontSize = 12.sp, lineHeight = 17.sp, color = Error)
            }
            HorizontalDivider(color = Border)
            SourceSelector(state, onSource)
        }
    }
}

@Composable
private fun SourceSelector(state: TargetState, onSource: (MicSource) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("手机录音源", fontSize = 13.sp, color = Muted, modifier = Modifier.weight(1f))
        Box {
            TextButton(onClick = { expanded = true }, enabled = !state.active) {
                Text(state.source.label)
                Spacer(Modifier.width(6.dp))
                Canvas(Modifier.size(10.dp)) {
                    val color = if (state.active) Muted else Green
                    drawLine(color, Offset(size.width * .17f, size.height * .36f), Offset(size.width / 2, size.height * .68f), 1.5.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(color, Offset(size.width / 2, size.height * .68f), Offset(size.width * .83f, size.height * .36f), 1.5.dp.toPx(), cap = StrokeCap.Round)
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                MicSource.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = { expanded = false; onSource(option) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MeasurementCard(state: TargetState) {
    Surface(modifier = Modifier.fillMaxWidth(), color = Deep, shape = CardShape) {
        BoxWithConstraints(Modifier.padding(horizontal = 17.dp, vertical = 16.dp)) {
            val compact = maxWidth < 285.dp
            Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Metric(
                        caption = "最近有效距离",
                        value = state.distance?.let { String.format(Locale.US, "%.3f", it) } ?: "—",
                        unit = "m",
                        size = if (compact) 37.sp else 47.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Box(Modifier.width(1.dp).height(49.dp).background(DarkDivider))
                    Metric(
                        caption = "有效刷新率",
                        value = state.rate?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                        unit = "Hz",
                        size = 26.sp,
                        modifier = Modifier.padding(start = 13.dp).width(if (compact) 91.dp else 107.dp)
                    )
                }
                HorizontalDivider(color = DarkDivider)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(6.dp).background(if (state.active) Mint else LightMuted, CircleShape))
                    val message = state.status.ifBlank {
                        if (state.link == LinkState.CONNECTED) "选择一种测距方式" else "连接电脑后开始测距"
                    }
                    Text(message, color = LightText, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
                }
                if (state.steps.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (result in state.steps) {
                            val color = when {
                                result > 0 -> Mint
                                result < 0 -> Warn
                                else -> DarkDivider
                            }
                            Box(Modifier.weight(1f).height(4.dp).background(color, CircleShape))
                        }
                    }
                    val valid = state.steps.count { it > 0 }
                    Text("第 ${state.turn} / 10 轮 · 有效 $valid", color = LightMuted, fontSize = 12.sp)
                } else if (state.turn > 0) {
                    val round = if (state.slot >= 0) "第 ${state.turn} 轮 · 追踪 ${state.slot + 1}" else "第 ${state.turn} 轮 · 双向"
                    Text(round, color = LightMuted, fontSize = 12.sp)
                }
                if (state.lastIssue != null) {
                    Text(state.lastIssue, color = Warn, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }
        }
    }
}

@Composable
private fun Metric(caption: String, value: String, unit: String, size: TextUnit, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(caption, color = LightMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontSize = size, fontWeight = FontWeight.SemiBold, color = LightText)) { append(value) }
                withStyle(SpanStyle(fontSize = 14.sp, color = LightMuted)) { append(" $unit") }
            },
            fontFamily = FontFamily.SansSerif,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
private fun MeasureActions(state: TargetState, onStart: (MeasureMode) -> Unit, onStop: () -> Unit) {
    Panel {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            if (state.active) {
                Button(
                    onClick = onStop,
                    enabled = state.canStop,
                    shape = ButtonShape,
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorSurface, contentColor = Error),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(if (state.phase == MeasurePhase.STOPPING) "正在结束…" else "结束测距")
                }
            } else {
                Text("测距方式", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Button(
                    onClick = { onStart(MeasureMode.PILOT) },
                    enabled = state.canStart,
                    shape = ButtonShape,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(MeasureMode.PILOT.title, fontWeight = FontWeight.SemiBold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    for (mode in listOf(MeasureMode.RANGE, MeasureMode.TRACK)) {
                        OutlinedButton(
                            onClick = { onStart(mode) },
                            enabled = state.canStart,
                            shape = ButtonShape,
                            modifier = Modifier.weight(1f)
                        ) { Text(mode.title, maxLines = 1) }
                    }
                }
            }
        }
    }
}
