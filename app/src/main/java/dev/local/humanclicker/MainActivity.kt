package dev.local.humanclicker

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.local.humanclicker.data.ProfileStore
import dev.local.humanclicker.domain.ClickMode
import dev.local.humanclicker.domain.ClickProfile
import dev.local.humanclicker.domain.IntervalDistribution
import dev.local.humanclicker.service.AutoClickAccessibilityService
import dev.local.humanclicker.service.ClickSession
import dev.local.humanclicker.service.OverlayBallService
import dev.local.humanclicker.ui.formatMultiPointsText
import dev.local.humanclicker.ui.parseMultiPointsText
import dev.local.humanclicker.util.canDrawOverlays
import dev.local.humanclicker.util.isAccessibilityServiceEnabled
import dev.local.humanclicker.util.openAccessibilitySettings
import dev.local.humanclicker.util.requestOverlayPermission

private sealed interface UiRoute {
    data object Home : UiRoute
    data class Edit(val profileId: String?) : UiRoute
}

class MainActivity : ComponentActivity() {

    private val notifyPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* optional */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            MaterialTheme {
                val vm: MainViewModel = viewModel()
                val store by vm.store.collectAsStateWithLifecycle()
                var route by rememberSaveable { mutableStateOf<UiRoute>(UiRoute.Home) }

                when {
                    !store.onboardingCompleted -> OnboardingScreen(
                        onDone = { vm.setOnboardingDone(true) },
                    )
                    route is UiRoute.Edit -> {
                        val id = (route as UiRoute.Edit).profileId
                        ProfileEditorScreen(
                            profileId = id,
                            store = store,
                            onBack = { route = UiRoute.Home },
                            onSave = { p ->
                                vm.saveProfile(p)
                                route = UiRoute.Home
                            },
                            onDelete = { delId ->
                                vm.deleteProfile(delId)
                                route = UiRoute.Home
                            },
                        )
                    }
                    else -> HomeScreen(
                        store = store,
                        onEdit = { pid -> route = UiRoute.Edit(pid) },
                        onNew = { route = UiRoute.Edit(null) },
                        onSetSelected = { vm.setSelectedProfile(it) },
                        onDoubleTapChange = { vm.setDoubleTapToStop(it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("首次使用请完成以下步骤：", style = MaterialTheme.typography.titleMedium)
        Text("1. 开启「类人连点」无障碍服务（用于执行手势）")
        Button(onClick = { ctx.openAccessibilitySettings() }) {
            Text("打开无障碍设置")
        }
        Text("2. 允许「显示在其他应用的上层」（悬浮球）")
        Button(onClick = { ctx.requestOverlayPermission() }) {
            Text("打开悬浮窗权限")
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text(
            "本工具仅供个人合法场景使用；请勿用于违反目标应用条款或法律法规的行为。",
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("我已完成引导，进入应用")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(
    store: ProfileStore,
    onEdit: (String) -> Unit,
    onNew: () -> Unit,
    onSetSelected: (String?) -> Unit,
    onDoubleTapChange: (Boolean) -> Unit,
) {
    val ctx = LocalContext.current
    var confirmStop by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("类人连点") })
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onNew) {
                Text("+")
            }
        },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .padding(16.dp)
                .fillMaxSize(),
        ) {
            val selectedId = store.selectedProfileId ?: store.profiles.firstOrNull()?.id
            val profile = store.profiles.firstOrNull { it.id == selectedId } ?: store.profiles.firstOrNull()

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("停止需二次点击悬浮球")
                Switch(
                    checked = store.doubleTapToStop,
                    onCheckedChange = onDoubleTapChange,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text("方案列表", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(store.profiles, key = { it.id }) { p ->
                    Card(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSetSelected(p.id) },
                    ) {
                        Row(
                            Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = p.id == selectedId,
                                onClick = { onSetSelected(p.id) },
                            )
                            Column(Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "模式: ${p.mode}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            TextButton(onClick = { onEdit(p.id) }) {
                                Text("编辑")
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (profile == null) return@Button
                        if (!ctx.isAccessibilityServiceEnabled(AutoClickAccessibilityService::class.java)) {
                            ctx.openAccessibilitySettings()
                            return@Button
                        }
                        ClickSession.activeProfile = profile
                        AutoClickAccessibilityService.requestStart(profile)
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("开始") }

                Button(
                    onClick = { confirmStop = true },
                    modifier = Modifier.weight(1f),
                ) { Text("停止") }
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    if (!ctx.canDrawOverlays()) {
                        ctx.requestOverlayPermission()
                        return@Button
                    }
                    OverlayBallService.start(ctx, store.doubleTapToStop)
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("显示悬浮球（前台通知）") }

            TextButton(
                onClick = { OverlayBallService.stop(ctx) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("隐藏悬浮球") }
        }
    }

    if (confirmStop) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text("确认停止？") },
            text = { Text("将停止连点任务（若正在运行）。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmStop = false
                        AutoClickAccessibilityService.requestStop()
                    },
                ) { Text("停止") }
            },
            dismissButton = {
                TextButton(onClick = { confirmStop = false }) { Text("取消") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileEditorScreen(
    profileId: String?,
    store: ProfileStore,
    onBack: () -> Unit,
    onSave: (ClickProfile) -> Unit,
    onDelete: (String) -> Unit,
) {
    val base = remember(profileId, store.profiles) {
        profileId?.let { id -> store.profiles.firstOrNull { it.id == id } } ?: ClickProfile()
    }

    var name by remember(base.id) { mutableStateOf(base.name) }
    var mode by remember(base.id) { mutableStateOf(base.mode) }
    var fixedX by remember(base.id) { mutableStateOf(base.fixedX.toString()) }
    var fixedY by remember(base.id) { mutableStateOf(base.fixedY.toString()) }
    var multiText by remember(base.id) { mutableStateOf(formatMultiPointsText(base.multiPoints)) }
    var regionL by remember(base.id) { mutableStateOf(base.regionLeft.toString()) }
    var regionT by remember(base.id) { mutableStateOf(base.regionTop.toString()) }
    var regionR by remember(base.id) { mutableStateOf(base.regionRight.toString()) }
    var regionB by remember(base.id) { mutableStateOf(base.regionBottom.toString()) }
    var mean by remember(base.id) { mutableStateOf(base.intervalMeanMs.toString()) }
    var minI by remember(base.id) { mutableStateOf(base.intervalMinMs.toString()) }
    var maxI by remember(base.id) { mutableStateOf(base.intervalMaxMs.toString()) }
    var std by remember(base.id) { mutableStateOf(base.intervalStdMs.toString()) }
    var triOff by remember(base.id) { mutableStateOf(base.triangularPeakOffsetMs.toString()) }
    var dist by remember(base.id) { mutableStateOf(base.distribution) }
    var tapMin by remember(base.id) { mutableStateOf(base.tapDurationMinMs.toString()) }
    var tapMax by remember(base.id) { mutableStateOf(base.tapDurationMaxMs.toString()) }
    var longP by remember(base.id) { mutableStateOf(base.longPauseProbability.toString()) }
    var longMin by remember(base.id) { mutableStateOf(base.longPauseMinMs.toString()) }
    var longMax by remember(base.id) { mutableStateOf(base.longPauseMaxMs.toString()) }
    var missP by remember(base.id) { mutableStateOf(base.missClickProbability.toString()) }
    var extraP by remember(base.id) { mutableStateOf(base.extraClickProbability.toString()) }

    var error by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (profileId == null) "新建方案" else "编辑方案") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("返回") }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            OutlinedTextField(name, { name = it }, label = { Text("方案名称") }, modifier = Modifier.fillMaxWidth())

            ModeDropdown(mode) { mode = it }
            DistDropdown(dist) { dist = it }

            when (mode) {
                ClickMode.FIXED -> {
                    OutlinedTextField(fixedX, { fixedX = it }, label = { Text("固定 X") })
                    OutlinedTextField(fixedY, { fixedY = it }, label = { Text("固定 Y") })
                }
                ClickMode.MULTI_LOOP -> {
                    Text("多点（每行 x,y）", style = MaterialTheme.typography.labelLarge)
                    OutlinedTextField(
                        multiText,
                        { multiText = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                    )
                }
                ClickMode.REGION_RANDOM -> {
                    OutlinedTextField(regionL, { regionL = it }, label = { Text("左") })
                    OutlinedTextField(regionT, { regionT = it }, label = { Text("上") })
                    OutlinedTextField(regionR, { regionR = it }, label = { Text("右") })
                    OutlinedTextField(regionB, { regionB = it }, label = { Text("下") })
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("间隔（毫秒）", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(mean, { mean = it }, label = { Text("均值 / 参考") })
            OutlinedTextField(minI, { minI = it }, label = { Text("最小") })
            OutlinedTextField(maxI, { maxI = it }, label = { Text("最大") })
            OutlinedTextField(std, { std = it }, label = { Text("正态标准差") })
            OutlinedTextField(triOff, { triOff = it }, label = { Text("三角峰值偏移") })

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("按压时长（毫秒）", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(tapMin, { tapMin = it }, label = { Text("最短") })
            OutlinedTextField(tapMax, { tapMax = it }, label = { Text("最长") })

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("行为模型（概率0~1）", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(longP, { longP = it }, label = { Text("长停顿概率") })
            OutlinedTextField(longMin, { longMin = it }, label = { Text("长停顿最短") })
            OutlinedTextField(longMax, { longMax = it }, label = { Text("长停顿最长") })
            OutlinedTextField(missP, { missP = it }, label = { Text("少点一次概率") })
            OutlinedTextField(extraP, { extraP = it }, label = { Text("多点一次概率") })

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        runCatching {
                            val pts = parseMultiPointsText(multiText).ifEmpty { base.multiPoints }
                            val p = base.copy(
                                name = name.ifBlank { base.name },
                                mode = mode,
                                fixedX = fixedX.toFloat(),
                                fixedY = fixedY.toFloat(),
                                multiPoints = pts,
                                regionLeft = regionL.toInt(),
                                regionTop = regionT.toInt(),
                                regionRight = regionR.toInt(),
                                regionBottom = regionB.toInt(),
                                intervalMeanMs = mean.toLong(),
                                intervalMinMs = minI.toLong(),
                                intervalMaxMs = maxI.toLong(),
                                intervalStdMs = std.toLong(),
                                triangularPeakOffsetMs = triOff.toLong(),
                                distribution = dist,
                                tapDurationMinMs = tapMin.toLong(),
                                tapDurationMaxMs = tapMax.toLong(),
                                longPauseProbability = longP.toFloat(),
                                longPauseMinMs = longMin.toLong(),
                                longPauseMaxMs = longMax.toLong(),
                                missClickProbability = missP.toFloat(),
                                extraClickProbability = extraP.toFloat(),
                            )
                            error = null
                            onSave(p)
                        }.onFailure { e ->
                            error = e.message ?: "保存失败，请检查数字格式"
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("保存") }

                if (profileId != null) {
                    Button(
                        onClick = { onDelete(profileId) },
                        modifier = Modifier.weight(1f),
                    ) { Text("删除") }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModeDropdown(mode: ClickMode, onChange: (ClickMode) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(
            mode.name,
            {},
            readOnly = true,
            label = { Text("点击模式") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ClickMode.entries.forEach { m ->
                DropdownMenuItem(
                    text = { Text(m.name) },
                    onClick = {
                        onChange(m)
                        expanded = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DistDropdown(dist: IntervalDistribution, onChange: (IntervalDistribution) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(
            dist.name,
            {},
            readOnly = true,
            label = { Text("间隔分布") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            IntervalDistribution.entries.forEach { d ->
                DropdownMenuItem(
                    text = { Text(d.name) },
                    onClick = {
                        onChange(d)
                        expanded = false
                    },
                )
            }
        }
    }
}
