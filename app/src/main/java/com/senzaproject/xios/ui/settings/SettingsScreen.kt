package com.senzaproject.xios.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.senzaproject.xios.core.data.AnimPreset
import com.senzaproject.xios.core.data.BadgeMode
import com.senzaproject.xios.core.data.IconMode
import com.senzaproject.xios.core.data.IconShape
import com.senzaproject.xios.core.data.Keys
import com.senzaproject.xios.core.data.ThemeMode
import com.senzaproject.xios.core.data.XiosSettings
import com.senzaproject.xios.ui.components.Chevron
import com.senzaproject.xios.ui.components.GlassButton
import com.senzaproject.xios.ui.components.IosSlider
import com.senzaproject.xios.ui.components.IosSwitch
import com.senzaproject.xios.ui.components.SegmentedControl
import com.senzaproject.xios.ui.components.plainClickable
import com.senzaproject.xios.ui.home.HomeViewModel
import com.senzaproject.xios.ui.theme.BackdropFill
import com.senzaproject.xios.ui.theme.LocalLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val DestructiveRed = Color(0xFFFF453A)

/** Pengumpul baris satu section; pemisah disisipkan otomatis di antara baris. */
private class SectionScope {
    val rows = mutableListOf<@Composable () -> Unit>()
    fun row(content: @Composable () -> Unit) {
        rows += content
    }
}

/** Grouped inset list: header kecil di atas kartu 20dp berlatar solid, pemisah 0.5dp dari teks. */
@Composable
private fun Section(title: String?, footer: String? = null, build: SectionScope.() -> Unit) {
    val look = LocalLook.current
    val scope = SectionScope().apply(build)
    Column(Modifier.fillMaxWidth().padding(top = 22.dp)) {
        if (title != null) {
            Text(
                title.uppercase(),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = look.panelSubtext,
                modifier = Modifier.padding(start = 20.dp, bottom = 7.dp)
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(look.panelBg)
        ) {
            scope.rows.forEachIndexed { i, row ->
                if (i > 0) {
                    Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(0.5.dp).background(look.hairline))
                }
                row()
            }
        }
        if (footer != null) {
            Text(
                footer,
                fontSize = 12.sp,
                color = look.panelSubtext,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 7.dp)
            )
        }
    }
}

@Composable
private fun RowShell(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val look = LocalLook.current
    RowShell {
        Text(label, fontSize = 16.sp, color = look.panelText, modifier = Modifier.weight(1f))
        IosSwitch(checked, onChange)
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, valueText: String, onChange: (Float) -> Unit) {
    val look = LocalLook.current
    Column(Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 16.sp, color = look.panelText, modifier = Modifier.weight(1f))
            Text(valueText, fontSize = 15.sp, color = look.panelSubtext)
        }
        IosSlider(value, range, onChange, Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun StepperRow(label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    val look = LocalLook.current
    RowShell {
        Text(label, fontSize = 16.sp, color = look.panelText, modifier = Modifier.weight(1f))
        Text(value.toString(), fontSize = 16.sp, color = look.panelSubtext, modifier = Modifier.padding(end = 12.dp))
        Row(
            Modifier
                .clip(RoundedCornerShape(9.dp))
                .background(look.panelText.copy(alpha = 0.10f)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "−",
                fontSize = 20.sp,
                color = look.panelText.copy(alpha = if (value > min) 1f else 0.3f),
                textAlign = TextAlign.Center,
                modifier = Modifier.width(46.dp).plainClickable { if (value > min) onChange(value - 1) }.padding(vertical = 3.dp)
            )
            Box(Modifier.width(0.5.dp).height(18.dp).background(look.hairline))
            Text(
                "+",
                fontSize = 20.sp,
                color = look.panelText.copy(alpha = if (value < max) 1f else 0.3f),
                textAlign = TextAlign.Center,
                modifier = Modifier.width(46.dp).plainClickable { if (value < max) onChange(value + 1) }.padding(vertical = 3.dp)
            )
        }
    }
}

/** Segmented control iOS dengan label di atasnya; semua opsi selalu terlihat penuh. */
@Composable
private fun <T> SegRow(label: String, options: List<T>, selected: T, name: (T) -> String, onSelect: (T) -> Unit) {
    val look = LocalLook.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(label, fontSize = 16.sp, color = look.panelText, modifier = Modifier.padding(bottom = 10.dp))
        SegmentedControl(
            options = options.map(name),
            selectedIndex = options.indexOf(selected).coerceAtLeast(0),
            onSelect = { onSelect(options[it]) }
        )
    }
}

/** Baris tindakan: teks kiri, subjudul kecil bila perlu, chevron kanan. */
@Composable
private fun ActionRow(
    label: String,
    subtitle: String? = null,
    destructive: Boolean = false,
    chevron: Boolean = true,
    onClick: () -> Unit
) {
    val look = LocalLook.current
    RowShell(Modifier.plainClickable(onClick)) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 16.sp, color = if (destructive) DestructiveRed else look.panelText)
            if (subtitle != null) {
                Text(subtitle, fontSize = 12.sp, color = look.panelSubtext, modifier = Modifier.padding(top = 2.dp))
            }
        }
        if (chevron) Chevron(look.panelSubtext.copy(alpha = 0.6f), Modifier.padding(start = 10.dp))
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val look = LocalLook.current
    RowShell {
        Text(label, fontSize = 16.sp, color = look.panelText, modifier = Modifier.weight(1f))
        Text(value, fontSize = 15.sp, color = look.panelSubtext)
    }
}

private fun shapeShort(s: IconShape) = when (s) {
    IconShape.SQUIRCLE -> "Squircle"
    IconShape.CIRCLE -> "Lingkaran"
    IconShape.ROUNDED -> "Kotak"
    IconShape.ORIGINAL -> "Asli"
}

/** Alert konfirmasi bergaya iOS: judul, pesan, dua tombol berdampingan. */
@Composable
private fun ConfirmDialog(title: String, message: String, confirmLabel: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val look = LocalLook.current
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.40f)).plainClickable(onCancel),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .width(278.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(look.panelBg)
                .plainClickable { },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = look.panelText,
                textAlign = TextAlign.Center, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp)
            )
            Text(
                message, fontSize = 13.sp, color = look.panelSubtext, textAlign = TextAlign.Center,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 18.dp)
            )
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(look.hairline))
            Row(Modifier.fillMaxWidth().height(46.dp)) {
                Box(Modifier.weight(1f).fillMaxSize().plainClickable(onCancel), contentAlignment = Alignment.Center) {
                    Text("Batal", fontSize = 17.sp, color = look.panelText)
                }
                Box(Modifier.width(0.5.dp).fillMaxSize().background(look.hairline))
                Box(Modifier.weight(1f).fillMaxSize().plainClickable(onConfirm), contentAlignment = Alignment.Center) {
                    Text(confirmLabel, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = DestructiveRed)
                }
            }
        }
    }
}

/**
 * Layar Setelan bergaya Pengaturan iOS: latar blur opak (Home di belakang tidak tembus), judul
 * besar yang menyusut saat scroll, scrim status bar, grouped inset list, dan tutup dengan tarik ke bawah.
 */
@Composable
fun SettingsScreen(vm: HomeViewModel, s: XiosSettings, topPad: Dp, bottomPad: Dp, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val look = LocalLook.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var confirmReset by remember { mutableStateOf(false) }

    BackHandler(enabled = true) { if (confirmReset) confirmReset = false else onClose() }

    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.setWallpaper(uri)
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val json = vm.exportJson()
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        ctx.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } != null
                    } catch (_: Exception) {
                        false
                    }
                }
                message = if (ok) "Layout diekspor." else "Gagal mengekspor layout."
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    try {
                        ctx.contentResolver.openInputStream(uri)?.use { String(it.readBytes()) }
                    } catch (_: Exception) {
                        null
                    }
                }
                message = if (text != null && vm.importJson(text)) "Layout dipulihkan." else "Berkas layout tidak valid."
            }
        }
    }

    val version = remember {
        try {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.0.0"
        } catch (_: Exception) {
            "1.0.0"
        }
    }

    val scroll = rememberScrollState()
    val collapseStart = with(density) { 40.dp.toPx() }
    val collapseSpan = with(density) { 24.dp.toPx() }
    val collapse by remember { derivedStateOf { ((scroll.value - collapseStart) / collapseSpan).coerceIn(0f, 1f) } }

    // Tarik ke bawah (saat daftar di paling atas) menggeser seluruh lembar mengikuti jari.
    var sheetY by remember { mutableFloatStateOf(0f) }
    val dismissPx = with(density) { 120.dp.toPx() }
    val connection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && sheetY > 0f) {
                    val next = (sheetY + available.y).coerceAtLeast(0f)
                    val used = next - sheetY
                    sheetY = next
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f) {
                    sheetY += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (sheetY > dismissPx || (sheetY > 0f && available.y > 1800f)) {
                    onClose()
                } else if (sheetY > 0f) {
                    animate(sheetY, 0f, animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f)) { v, _ -> sheetY = v }
                }
                return Velocity.Zero
            }
        }
    }

    val scrimBase = if (look.dark) Color(0xFF101319) else Color(0xFFE9ECF2)

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { translationY = sheetY }
            .nestedScroll(connection)
            .plainClickable { }
    ) {
        BackdropFill(Modifier.fillMaxSize())

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(start = 16.dp, end = 16.dp, top = topPad + 44.dp, bottom = bottomPad + 40.dp)
        ) {
            Text(
                "Setelan",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = look.panelText,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp).graphicsLayer { alpha = 1f - collapse }
            )
            message?.let {
                Text(it, fontSize = 13.sp, color = look.panelSubtext, modifier = Modifier.padding(top = 6.dp, start = 4.dp))
            }

            Section("Layar Utama") {
                row { StepperRow("Kolom", s.gridCols, 3, 6) { vm.setSetting(Keys.cols, it) } }
                row { StepperRow("Baris", s.gridRows, 4, 8) { vm.setSetting(Keys.rows, it) } }
                row { SliderRow("Ukuran ikon", s.iconScale, 0.7f..1.2f, "${(s.iconScale * 100).roundToInt()}%") { vm.setSetting(Keys.iconScale, it) } }
                row { SliderRow("Ukuran label", s.labelScale, 0.8f..1.4f, "${(s.labelScale * 100).roundToInt()}%") { vm.setSetting(Keys.labelScale, it) } }
                row { SwitchRow("Tampilkan label", s.showLabels) { vm.setSetting(Keys.showLabels, it) } }
                row { SwitchRow("Kunci layout", s.lockLayout) { vm.setSetting(Keys.lockLayout, it) } }
            }
            Section("Ikon") {
                row { SegRow("Bentuk", IconShape.values().toList(), s.iconShape, ::shapeShort) { vm.setSetting(Keys.iconShape, it.name) } }
                row { SegRow("Mode", IconMode.values().toList(), s.iconMode, { it.label }) { vm.setSetting(Keys.iconMode, it.name) } }
            }
            Section("Tampilan") {
                row { SegRow("Tema", ThemeMode.values().toList(), s.theme, { it.label }) { vm.setSetting(Keys.theme, it.name) } }
                row { SwitchRow("Blur kaca", s.blur) { vm.setSetting(Keys.blur, it) } }
                row { SliderRow("Kekuatan blur", s.blurStrength, 0f..1f, "${(s.blurStrength * 100).roundToInt()}%") { vm.setSetting(Keys.blurStrength, it) } }
                row { SliderRow("Tint dock", s.dockTint, 0f..1f, "${(s.dockTint * 100).roundToInt()}%") { vm.setSetting(Keys.dockTint, it) } }
                row { SwitchRow("Aksen dari wallpaper", s.autoAccent) { vm.setSetting(Keys.autoAccent, it) } }
                row { SwitchRow("Paralaks wallpaper", s.parallax) { vm.setSetting(Keys.parallax, it) } }
                row { ActionRow("Pilih wallpaper dari galeri") { wallpaperPicker.launch("image/*") } }
                row { ActionRow("Kembalikan wallpaper bawaan", chevron = false) { vm.resetWallpaper() } }
            }
            Section("Animasi & Haptic") {
                row { SegRow("Gaya animasi", AnimPreset.values().toList(), s.animPreset, { it.label }) { vm.setSetting(Keys.animPreset, it.name) } }
                row { SliderRow("Kecepatan animasi", s.animSpeed, 0.5f..2f, "${(s.animSpeed * 100).roundToInt()}%") { vm.setSetting(Keys.animSpeed, it) } }
                row { SwitchRow("Kurangi gerakan", s.reduceMotion) { vm.setSetting(Keys.reduceMotion, it) } }
                row { SwitchRow("Haptic", s.haptics) { vm.setSetting(Keys.haptics, it) } }
            }
            Section("Badge Notifikasi") {
                row { SegRow("Tampilan", BadgeMode.values().toList(), s.badgeMode, { it.label }) { vm.setSetting(Keys.badgeMode, it.name) } }
                row {
                    ActionRow("Akses notifikasi", subtitle = "Dibutuhkan agar badge tampil") {
                        try {
                            ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: Exception) {
                        }
                    }
                }
            }
            Section("Sistem") {
                row {
                    ActionRow("Jadikan launcher default") {
                        try {
                            ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: Exception) {
                        }
                    }
                }
                row { ActionRow("Ekspor layout") { exportLauncher.launch("xios-layout.json") } }
                row { ActionRow("Impor layout") { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) } }
                row { ActionRow("Reset layout", destructive = true, chevron = false) { confirmReset = true } }
            }
            Section("Tentang") {
                row { InfoRow("XIOS Launcher", version) }
                row { InfoRow("Pengembang", "SenzaProject") }
                row { InfoRow("Font", "Inter (SIL OFL 1.1)") }
            }
        }

        // Scrim status bar: jam, sinyal, dan baterai tetap terbaca saat konten di-scroll.
        Box(
            Modifier
                .fillMaxWidth()
                .height(topPad + 12.dp)
                .background(Brush.verticalGradient(listOf(scrimBase.copy(alpha = 0.85f), Color.Transparent)))
        )
        // Bar atas: judul kecil di tengah muncul saat judul besar menyusut; "Selesai" tetap di kanan.
        Box(Modifier.fillMaxWidth().height(topPad + 44.dp)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = collapse }
                    .background(look.panelBg)
            )
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .graphicsLayer { alpha = collapse }
                    .background(look.hairline)
            )
            Text(
                "Setelan",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = look.panelText,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
                    .graphicsLayer { alpha = collapse }
            )
            GlassButton(
                "Selesai", onClose,
                Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 5.dp),
                color = look.panelText
            )
        }

        if (confirmReset) {
            ConfirmDialog(
                title = "Reset layout?",
                message = "Susunan ikon, folder, dan dock akan dikembalikan ke bawaan.",
                confirmLabel = "Reset",
                onConfirm = {
                    vm.resetLayout()
                    confirmReset = false
                    message = "Layout direset."
                },
                onCancel = { confirmReset = false }
            )
        }
    }
}
