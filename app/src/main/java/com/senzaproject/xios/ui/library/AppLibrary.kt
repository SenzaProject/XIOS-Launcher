@file:OptIn(ExperimentalFoundationApi::class)

package com.senzaproject.xios.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import com.senzaproject.xios.ui.theme.LocalMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.senzaproject.xios.app.Graph
import com.senzaproject.xios.core.common.Haptics
import com.senzaproject.xios.core.model.AppCategory
import com.senzaproject.xios.core.model.AppInfo
import com.senzaproject.xios.ui.components.AppIconImage
import com.senzaproject.xios.ui.components.GlassButton
import com.senzaproject.xios.ui.components.SearchGlyph
import com.senzaproject.xios.ui.components.TapTarget
import com.senzaproject.xios.ui.components.labelStyle
import com.senzaproject.xios.ui.components.plainClickable
import com.senzaproject.xios.ui.theme.GlassSurface
import kotlinx.coroutines.launch
import java.util.Locale

private fun letterOf(label: String): Char {
    val c = label.trim().firstOrNull()?.uppercaseChar() ?: '#'
    return if (c in 'A'..'Z') c else '#'
}

/**
 * App Library: kartu kategori kaca (2x2 ikon), pencarian "App Library" dengan daftar A–Z
 * dan indeks huruf di sisi kanan. Ketuk kartu untuk membuka isi kategori.
 */
@Composable
fun LibraryScreen(
    apps: List<AppInfo>,
    libraryOnly: Set<String>,
    topPad: Dp,
    bottomPad: Dp,
    active: Boolean,
    onLaunch: (AppInfo, Rect) -> Unit,
    onAddToHome: (AppInfo) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    var openCategory by remember { mutableStateOf<AppCategory?>(null) }
    var sheetApp by remember { mutableStateOf<AppInfo?>(null) }
    val focus = LocalFocusManager.current
    val searching = focused || query.isNotEmpty()
    val motion = LocalMotion.current
    val catProg = remember { Animatable(0f) }
    var shownCategory by remember { mutableStateOf<AppCategory?>(null) }
    var catOrigin by remember { mutableStateOf(Offset(0.5f, 0.4f)) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    // Buka: zoom dari kartu; tutup: kebalikannya (komposisi dipertahankan sampai animasi selesai).
    LaunchedEffect(openCategory) {
        if (openCategory != null) {
            shownCategory = openCategory
            catProg.animateTo(1f, motion.spec<Float>())
        } else {
            catProg.animateTo(0f, motion.spec<Float>())
            shownCategory = null
        }
    }

    BackHandler(enabled = sheetApp != null || searching || openCategory != null) {
        when {
            sheetApp != null -> sheetApp = null
            searching -> {
                query = ""
                focus.clearFocus()
            }
            else -> openCategory = null
        }
    }
    LaunchedEffect(active) {
        if (!active) {
            query = ""
            openCategory = null
            sheetApp = null
            focus.clearFocus()
        }
    }

    val categories = remember(apps) {
        AppCategory.values().mapNotNull { c ->
            apps.filter { it.category == c }.takeIf { it.isNotEmpty() }?.let { c to it }
        }
    }

    Box(Modifier.fillMaxSize().onSizeChanged { rootSize = it }) {
        Column(Modifier.fillMaxSize().padding(top = topPad)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassSurface(
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(22.dp),
                    tint = 1.3f,
                    elevation = 4.dp
                ) {
                    Row(
                        Modifier.fillMaxSize().padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SearchGlyph(Color.White.copy(alpha = 0.7f))
                        Box(Modifier.weight(1f).padding(start = 8.dp)) {
                            if (query.isEmpty()) {
                                Text("Pustaka Aplikasi", fontSize = 16.sp, color = Color.White.copy(alpha = 0.6f))
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 16.sp),
                                cursorBrush = SolidColor(Color.White),
                                modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
                            )
                        }
                        if (query.isNotEmpty()) {
                            Text(
                                "✕",
                                fontSize = 14.sp,
                                color = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.plainClickable { query = "" }.padding(6.dp)
                            )
                        }
                    }
                }
                if (searching) {
                    Text(
                        "Batal",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .plainClickable {
                                query = ""
                                focus.clearFocus()
                            }
                    )
                }
            }

            when {
                searching -> SearchResults(apps, query, bottomPad, onLaunch) { sheetApp = it }
                else -> Box(Modifier.fillMaxSize()) {
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            val p = catProg.value.coerceIn(0f, 1f)
                            scaleX = 1f - 0.06f * p
                            scaleY = 1f - 0.06f * p
                            alpha = 1f - p
                        }
                    ) {
                        CategoryGrid(
                            categories, bottomPad, onLaunch,
                            { cat, rect ->
                                if (rootSize.width > 0 && rootSize.height > 0) {
                                    catOrigin = Offset(
                                        (rect.center.x / rootSize.width).coerceIn(0f, 1f),
                                        (rect.center.y / rootSize.height).coerceIn(0f, 1f)
                                    )
                                }
                                openCategory = cat
                            }
                        ) { sheetApp = it }
                    }
                    val sc = shownCategory
                    if (sc != null) {
                        Box(
                            Modifier.fillMaxSize().graphicsLayer {
                                val p = catProg.value.coerceIn(0f, 1f)
                                val z = 0.86f + 0.14f * p
                                scaleX = z
                                scaleY = z
                                alpha = p
                                transformOrigin = TransformOrigin(catOrigin.x, catOrigin.y)
                            }
                        ) {
                            CategoryPage(sc, apps.filter { it.category == sc }, bottomPad, { openCategory = null }, onLaunch) {
                                sheetApp = it
                            }
                        }
                    }
                }
            }
        }

        val sheet = sheetApp
        if (sheet != null) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).plainClickable { sheetApp = null },
                contentAlignment = Alignment.BottomCenter
            ) {
                GlassSurface(
                    Modifier.padding(16.dp).padding(bottom = bottomPad).fillMaxWidth().plainClickable { },
                    shape = RoundedCornerShape(26.dp),
                    tint = 2.4f
                ) {
                    Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(sheet.label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(12.dp))
                        if (sheet.key in libraryOnly) {
                            GlassButton("Tambah ke Layar Utama", {
                                onAddToHome(sheet)
                                sheetApp = null
                            }, Modifier.fillMaxWidth())
                        } else {
                            Text("Sudah ada di Layar Utama", fontSize = 13.sp, color = Color.White.copy(alpha = 0.7f))
                        }
                        Spacer(Modifier.height(8.dp))
                        GlassButton("Tutup", { sheetApp = null }, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryGrid(
    categories: List<Pair<AppCategory, List<AppInfo>>>,
    bottomPad: Dp,
    onLaunch: (AppInfo, Rect) -> Unit,
    onOpen: (AppCategory, Rect) -> Unit,
    onLong: (AppInfo) -> Unit
) {
    // Margin kiri-kanan 18dp, jarak antar kartu 14dp, ruang napas bawah >= inset + 24dp.
    LazyColumn(
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = bottomPad + 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(categories.chunked(2)) { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { (cat, list) ->
                    CategoryCard(cat, list, Modifier.weight(1f), onLaunch, { rect -> onOpen(cat, rect) }, onLong)
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Kartu kategori ala iOS: kuadran 2x2 (3 ikon penuh + 4 ikon mini bila isi > 4). */
@Composable
private fun CategoryCard(
    category: AppCategory,
    list: List<AppInfo>,
    modifier: Modifier,
    onLaunch: (AppInfo, Rect) -> Unit,
    onOpen: (Rect) -> Unit,
    onLong: (AppInfo) -> Unit
) {
    val preview = libraryPreview(list.size)
    Column(modifier) {
        TapTarget(Modifier.fillMaxWidth().aspectRatio(1f), onTap = onOpen) {
            GlassSurface(Modifier.fillMaxSize(), shape = RoundedCornerShape(26.dp), tint = 1.2f, elevation = 8.dp) {
                Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (r in 0..1) {
                        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (c in 0..1) {
                                val i = r * 2 + c
                                Box(Modifier.weight(1f).fillMaxHeight()) {
                                    if (i < preview.full) {
                                        list.getOrNull(i)?.let { app ->
                                            TapTarget(
                                                Modifier.fillMaxSize(),
                                                onLongTap = { onLong(app) },
                                                onTap = { onLaunch(app, it) }
                                            ) { AppIconImage(app, 120, Modifier.fillMaxSize(), depthShadow = true) }
                                        }
                                    } else if (i == 3 && preview.mini > 0) {
                                        val rest = list.drop(3).take(preview.mini)
                                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            for (rr in 0..1) {
                                                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    for (cc in 0..1) {
                                                        Box(Modifier.weight(1f).fillMaxHeight()) {
                                                            rest.getOrNull(rr * 2 + cc)?.let { AppIconImage(it, 64, Modifier.fillMaxSize()) }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Text(
            category.label,
            style = labelStyle(12f),
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AppCell(app: AppInfo, onLaunch: (AppInfo, Rect) -> Unit, onLong: (AppInfo) -> Unit, modifier: Modifier = Modifier) {
    TapTarget(modifier, onLongTap = { onLong(app) }, onTap = { onLaunch(app, it) }) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AppIconImage(app, 150, Modifier.size(60.dp), depthShadow = true)
            Text(
                app.label,
                style = labelStyle(11f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp)
            )
        }
    }
}

@Composable
private fun CategoryPage(
    category: AppCategory,
    list: List<AppInfo>,
    bottomPad: Dp,
    onBack: () -> Unit,
    onLaunch: (AppInfo, Rect) -> Unit,
    onLong: (AppInfo) -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .plainClickable { }
            // Geser dari tepi kiri untuk kembali (hanya gestur yang dimulai di tepi yang diklaim).
            .pointerInput(Unit) {
                val edge = 24.dp.toPx()
                val trigger = 72.dp.toPx()
                val slop = 8.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (down.position.x > edge) return@awaitEachGesture
                    var total = 0f
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        total += change.positionChange().x
                        if (total > slop) change.consume()
                    }
                    if (total > trigger) onBack()
                }
            }
    ) {
        Text(
            "‹ Pustaka",
            fontSize = 16.sp,
            color = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.padding(start = 14.dp, top = 2.dp).plainClickable(onBack).padding(horizontal = 6.dp, vertical = 8.dp)
        )
        Text(
            category.label,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 20.dp, bottom = 4.dp)
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = bottomPad + 32.dp)
        ) {
            items(list, key = { it.key }) { app -> AppCell(app, onLaunch, onLong) }
        }
    }
}

@Composable
private fun SearchResults(
    apps: List<AppInfo>,
    query: String,
    bottomPad: Dp,
    onLaunch: (AppInfo, Rect) -> Unit,
    onLong: (AppInfo) -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val q = query.trim()
    val groups = remember(apps, q) {
        apps.filter { q.isEmpty() || it.label.contains(q, ignoreCase = true) }
            .groupBy { letterOf(it.label) }
            .toSortedMap(compareBy { if (it == '#') '[' else it })
    }
    val letters = groups.keys.toList()
    val indexOfLetter = remember(groups) {
        val map = HashMap<Char, Int>()
        var running = 0
        groups.forEach { (letter, list) ->
            map[letter] = running
            running += 1 + list.size
        }
        map
    }
    var lastLetter by remember { mutableStateOf<Char?>(null) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 20.dp, end = 40.dp, top = 8.dp, bottom = bottomPad + 24.dp)
        ) {
            groups.forEach { (letter, list) ->
                item(key = "h$letter") {
                    Text(
                        letter.toString(),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                items(list, key = { it.key }) { app ->
                    TapTarget(Modifier.fillMaxWidth(), onLongTap = { onLong(app) }, onTap = { onLaunch(app, it) }) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            AppIconImage(app, 120, Modifier.size(44.dp))
                            Text(app.label, fontSize = 16.sp, modifier = Modifier.padding(start = 14.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        if (letters.size > 1) {
            fun jump(y: Float, height: Float) {
                if (height <= 0f) return
                val i = ((y / height) * letters.size).toInt().coerceIn(0, letters.size - 1)
                val letter = letters[i]
                if (letter != lastLetter) {
                    lastLetter = letter
                    Graph.haptics.perform(view, Haptics.Kind.TICK)
                    scope.launch { listState.scrollToItem(indexOfLetter[letter] ?: 0) }
                }
            }
            Column(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 4.dp)
                    .width(28.dp)
                    .pointerInput(letters) {
                        detectTapGestures(onPress = { off ->
                            jump(off.y, size.height.toFloat())
                            tryAwaitRelease()
                            lastLetter = null
                        })
                    }
                    .pointerInput(letters) {
                        detectVerticalDragGestures(
                            onDragEnd = { lastLetter = null },
                            onVerticalDrag = { change, _ -> jump(change.position.y, size.height.toFloat()) }
                        )
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                letters.forEach {
                    Text(it.toString(), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.padding(vertical = 1.dp))
                }
            }
        }
        if (groups.isEmpty()) {
            Text(
                "Tidak ada hasil untuk “$q”",
                color = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 40.dp)
            )
        }
    }
}
