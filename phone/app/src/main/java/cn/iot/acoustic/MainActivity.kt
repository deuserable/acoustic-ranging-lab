package cn.iot.acoustic

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    internal var client: TargetClient? = null
        private set
    private var screen by mutableStateOf(TargetState())
    private var pendingMode: MeasureMode? = null
    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val mode = pendingMode
        pendingMode = null
        if (granted && mode != null) {
            requestStart(mode)
        } else if (!granted) {
            screen = screen.copy(lastIssue = "请在系统的应用权限中允许使用麦克风")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val background = 0xffedf2ef.toInt()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(background, background),
            navigationBarStyle = SystemBarStyle.light(background, background)
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream = AudioManager.STREAM_MUSIC
        screen = screen.copy(host = getSharedPreferences("target", MODE_PRIVATE).getString("host", "") ?: "")
        setContent {
            RangingTheme {
                TargetScreen(
                    state = screen,
                    onHost = { screen = screen.copy(host = it, connectionIssue = null) },
                    onConnection = ::toggleConnection,
                    onSource = { screen = screen.copy(source = it) },
                    onStart = ::requestStart,
                    onStop = ::requestStop
                )
            }
        }
    }

    private fun toggleConnection() {
        client?.let {
            it.disconnect()
            return
        }
        val parts = screen.host.trim().split('.')
        val octets = parts.map { part ->
            part.takeIf { it.isNotEmpty() && it.all { digit -> digit in '0'..'9' } }?.toIntOrNull()
        }
        if (octets.size != 4 || octets.any { it !in 0..255 }) {
            screen = screen.copy(connectionIssue = "请输入电脑显示的 IPv4 地址")
            return
        }
        val ip = octets.joinToString(".")
        getSharedPreferences("target", MODE_PRIVATE).edit().putString("host", ip).apply()
        val peer = TargetClient(this)
        client = peer
        screen = screen.copy(host = ip, link = LinkState.CONNECTING, connectionIssue = null)
        peer.connect(ip)
    }

    private fun requestStart(mode: MeasureMode) {
        val peer = client ?: return
        if (!screen.canStart || pendingMode != null) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingMode = mode
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        screen = screen.copy(
            phase = MeasurePhase.STARTING,
            mode = mode,
            distance = null,
            rate = null,
            turn = 0,
            slot = -1,
            steps = if (mode == MeasureMode.PILOT) List(10) { 0 } else emptyList(),
            status = "正在开启两端音频…",
            lastIssue = null
        )
        peer.start(mode.key, screen.source.key)
    }

    private fun requestStop() {
        if (!screen.canStop) return
        finishing()
        client?.stop()
    }

    internal fun connected() {
        screen = screen.copy(
            link = LinkState.CONNECTED,
            connectionIssue = null,
            status = if (screen.mode == null) "选择一种测距方式" else screen.status
        )
    }

    internal fun disconnected(reason: String) {
        client = null
        pendingMode = null
        screen = screen.copy(
            link = LinkState.OFFLINE,
            phase = MeasurePhase.IDLE,
            connectionIssue = reason.takeUnless { it == "已断开连接" },
            status = if (screen.phase != MeasurePhase.IDLE) "连接中断，测距已结束" else screen.status
        )
    }

    internal fun running(mode: String) {
        if (screen.phase == MeasurePhase.STOPPING) return
        val name = MeasureMode.entries.firstOrNull { it.key == mode }?.title ?: "测距中"
        screen = screen.copy(phase = MeasurePhase.RUNNING, status = name)
    }

    internal fun finishing() {
        screen = screen.copy(phase = MeasurePhase.STOPPING, status = "正在结束并保存…")
    }

    internal fun result(r: Int, k: Int, ok: Boolean, d: Double?, rate: Double, reason: String, mode: String) {
        val steps = screen.steps
        val progress = if (mode == "pilot" && r in 1..steps.size) {
            steps.toMutableList().apply { this[r - 1] = if (ok) 1 else -1 }
        } else {
            steps
        }
        screen = screen.copy(
            distance = if (ok && d != null) d else screen.distance,
            rate = rate,
            turn = r,
            slot = k,
            lastIssue = if (ok) null else reason.ifBlank { "本轮未得到有效结果" },
            steps = progress
        )
    }

    internal fun idle(status: String, finalRate: Double? = null) {
        screen = screen.copy(
            phase = MeasurePhase.IDLE,
            status = if (status == "完成") "测距完成" else status,
            rate = finalRate ?: screen.rate
        )
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) requestStop()
    }

    override fun onDestroy() {
        client?.disconnect()
        client = null
        super.onDestroy()
    }
}
