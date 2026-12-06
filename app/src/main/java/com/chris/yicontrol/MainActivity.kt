package com.chris.yicontrol

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------------------
// Thème : clair ou sombre selon le réglage du téléphone
// ---------------------------------------------------------------------------
private val LightColors = lightColorScheme(
    primary = Color(0xFF1A6DFF), onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E6FF), onPrimaryContainer = Color(0xFF001A41),
    secondary = Color(0xFF0E7C86), onSecondary = Color.White,
    secondaryContainer = Color(0xFFC9ECEF), onSecondaryContainer = Color(0xFF00282C),
    tertiary = Color(0xFFFF7A1A), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDCC2), onTertiaryContainer = Color(0xFF2D1300),
    background = Color(0xFFF4F7FD), onBackground = Color(0xFF171B24),
    surface = Color(0xFFF4F7FD), onSurface = Color(0xFF171B24),
    surfaceVariant = Color(0xFFE3E9F5), onSurfaceVariant = Color(0xFF434A5B),
    outline = Color(0xFF737B8E),
    error = Color(0xFFBA1A1A), onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8DB8FF), onPrimary = Color(0xFF002F6C),
    primaryContainer = Color(0xFF1D4FA8), onPrimaryContainer = Color(0xFFD9E6FF),
    secondary = Color(0xFF7FD6DD), onSecondary = Color(0xFF00363B),
    secondaryContainer = Color(0xFF00505A), onSecondaryContainer = Color(0xFFC9ECEF),
    tertiary = Color(0xFFFFB27A), onTertiary = Color(0xFF4B2400),
    tertiaryContainer = Color(0xFF7A3E00), onTertiaryContainer = Color(0xFFFFDCC2),
    background = Color(0xFF0B0F17), onBackground = Color(0xFFE2E6F0),
    surface = Color(0xFF0B0F17), onSurface = Color(0xFFE2E6F0),
    surfaceVariant = Color(0xFF1C2433), onSurfaceVariant = Color(0xFFB7C0D4),
    outline = Color(0xFF7E889C),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005)
)

@Composable
private fun YiTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) DarkColors else LightColors
    val view = LocalView.current
    SideEffect {
        val w = (view.context as android.app.Activity).window
        w.statusBarColor = scheme.background.toArgb()
        w.navigationBarColor = scheme.surfaceVariant.toArgb()
        WindowCompat.getInsetsController(w, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

// ---------------------------------------------------------------------------
// Mise en forme des valeurs renvoyées par la caméra
// ---------------------------------------------------------------------------
private fun prettyVideo(s: String): String {
    val m = Regex("""(\d+)x(\d+)\s+(\d+)P\s+(\d+:\d+)(\s+super)?""").matchEntire(s.trim()) ?: return s
    val (w, h, fps, ratio, sup) = m.destructured
    return "$w×$h · $fps i/s · $ratio" + (if (sup.isNotBlank()) " · super" else "")
}

private fun prettyPhoto(s: String): String {
    val champ = when {
        s.endsWith("fov:w") -> " · champ large"
        s.endsWith("fov:m") -> " · champ moyen"
        else -> ""
    }
    val base = s.replace(Regex("""\s*fov:[a-z]\s*$"""), "").trim()
    return base.replace("x", "×") + champ
}

private fun shortVideo(s: String): String {
    val m = Regex("""(\d+)x(\d+)\s+(\d+)P""").find(s) ?: return s
    val h = m.groupValues[2].toIntOrNull() ?: return s
    val res = when { h >= 2100 -> "4K"; h >= 1500 -> "2.7K"; else -> "${h}p" }
    return "$res · ${m.groupValues[3]} i/s"
}

private fun shortPhoto(s: String): String {
    val mp = Regex("""^(\d+)\s*M""").find(s)?.groupValues?.get(1)?.let { "$it MP" } ?: s
    val champ = when {
        s.endsWith("fov:w") -> " · large"
        s.endsWith("fov:m") -> " · moyen"
        else -> ""
    }
    return mp + champ
}

private fun fovLabel(v: String) = when (v) {
    "wide" -> "Large"
    "medium" -> "Moyen"
    "narrow" -> "Étroit"
    else -> v
}

private fun mmss(s: Int) = "%02d:%02d".format(s / 60, s % 60)

// ---------------------------------------------------------------------------
// Petits éléments d'interface réutilisables
// ---------------------------------------------------------------------------
@Composable
private fun Pill(text: String, container: Color, content: Color) {
    Surface(color = container, contentColor = content, shape = RoundedCornerShape(50)) {
        Text(text, Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun SettingRow(title: String, value: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
        Text("Changer", style = MaterialTheme.typography.labelLarge,
            color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun ChoiceDialog(
    title: String, options: List<String>, current: String?,
    label: (String) -> String, onPick: (String) -> Unit, onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } },
        title = { Text(title) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                options.forEach { o ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(o) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = o == current, onClick = { onPick(o) })
                        Text(label(o), Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    )
}

/** Une case de la galerie : miniature chargée à la demande. */
@Composable
private fun Tile(path: String, loader: suspend (String) -> Bitmap?, onClick: () -> Unit) {
    var bmp by remember(path) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(path) { mutableStateOf(false) }
    LaunchedEffect(path) {
        val b = loader(path)
        if (b != null) bmp = b else failed = true
    }
    val video = CameraClient.isVideo(path)
    Box(
        Modifier.aspectRatio(1f).clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) {
            Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else if (failed) {
            Text(if (video) "🎬" else "🖼", fontSize = 30.sp)
        } else {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        }
        if (video) {
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(Color(0x99000000)),
                contentAlignment = Alignment.Center
            ) { Text("▶", color = Color.White, fontSize = 16.sp) }
        }
        Text(
            path.substringAfterLast('/').substringBeforeLast('.'),
            Modifier.align(Alignment.BottomStart).padding(6.dp)
                .clip(RoundedCornerShape(8.dp)).background(Color(0x99000000))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            color = Color.White, fontSize = 10.sp)
    }
}

// ---------------------------------------------------------------------------
// Activité
// ---------------------------------------------------------------------------
class MainActivity : ComponentActivity() {
    private val cam = CameraClient()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            YiTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Screen() }
            }
        }
    }

    override fun onDestroy() { cam.close(); super.onDestroy() }

    @Composable
    fun PreviewBox(p: ExoPlayer, modifier: Modifier) {
        AndroidView(
            factory = { PlayerView(it).apply { useController = false; player = p } },
            update = { it.player = p },
            modifier = modifier)
    }

    /** Visionneuse plein écran : photo agrandie ou lecture de la vidéo depuis la caméra. */
    @Composable
    fun Viewer(path: String, onSave: () -> Unit, onClose: () -> Unit) {
        val ctx = LocalContext.current
        val video = CameraClient.isVideo(path)
        var bmp by remember(path) { mutableStateOf<Bitmap?>(null) }
        var err by remember(path) { mutableStateOf<String?>(null) }
        var vp by remember(path) { mutableStateOf<ExoPlayer?>(null) }

        LaunchedEffect(path) {
            if (!video) {
                try {
                    bmp = withContext(Dispatchers.IO) {
                        val b = cam.fetchBytes(path)
                        BitmapFactory.decodeByteArray(b, 0, b.size,
                            BitmapFactory.Options().apply { inSampleSize = 2 })
                    }
                } catch (e: Exception) { err = e.message ?: "erreur" }
            }
        }
        DisposableEffect(path) {
            if (video) {
                val pl = ExoPlayer.Builder(ctx).build().apply {
                    setMediaItem(MediaItem.fromUri("http://${CameraClient.IP}$path"))
                    addListener(object : Player.Listener {
                        override fun onPlayerError(error: PlaybackException) {
                            err = "Lecture impossible (${error.errorCodeName}). Utilisez « Enregistrer » puis lisez la vidéo sur le téléphone."
                        }
                    })
                    prepare(); playWhenReady = true
                }
                vp = pl
                onDispose { pl.release(); vp = null }
            } else {
                onDispose { }
            }
        }

        Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = Color.Black) {
                Column(Modifier.fillMaxSize().systemBarsPadding()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        val b = bmp
                        val exo = vp
                        if (video && exo != null) {
                            AndroidView(
                                factory = { PlayerView(it).apply { useController = true; player = exo } },
                                update = { it.player = exo },
                                modifier = Modifier.fillMaxSize())
                        } else if (b != null) {
                            Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        } else if (err == null) {
                            CircularProgressIndicator(color = Color.White)
                        }
                        err?.let {
                            Text(it, color = Color.White, textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp))
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(onClick = onSave, modifier = Modifier.weight(1f)) { Text("💾 Enregistrer") }
                        OutlinedButton(onClick = onClose, modifier = Modifier.weight(1f)) {
                            Text("Fermer", color = Color.White)
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun Screen() {
        val ctx = LocalContext.current
        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current
        val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        var status by remember { mutableStateOf("Prêt. Connectez le téléphone au WiFi de la caméra.") }
        var connected by remember { mutableStateOf(false) }
        var lost by remember { mutableStateOf(false) }
        var recording by remember { mutableStateOf(false) }
        var recSeconds by remember { mutableStateOf(0) }
        var files by remember { mutableStateOf(listOf<String>()) }
        var info by remember { mutableStateOf("") }
        var photo by remember { mutableStateOf<Bitmap?>(null) }
        var player by remember { mutableStateOf<ExoPlayer?>(null) }
        var battery by remember { mutableStateOf<Int?>(null) }
        var all by remember { mutableStateOf(mapOf<String, String>()) }
        var optVideo by remember { mutableStateOf(listOf<String>()) }
        var optPhoto by remember { mutableStateOf(listOf<String>()) }
        var optFov by remember { mutableStateOf(listOf<String>()) }
        var dialog by remember { mutableStateOf<String?>(null) }
        var tab by remember { mutableStateOf(0) }
        var viewing by remember { mutableStateOf<String?>(null) }
        var filter by remember { mutableStateOf("all") }

        fun run(label: String, block: suspend () -> Unit) = scope.launch {
            status = "$label…"
            try {
                withContext(Dispatchers.IO) { block() }
                cam.battery?.let { battery = it }
                status = "$label : OK"
            } catch (e: Exception) {
                status = "$label : erreur (${e.message})"
                // Session perdue (caméra éteinte, WiFi coupé…) : on le dit clairement et on propose de se reconnecter.
                if (connected && (e is java.net.SocketException || e.message?.contains("Connexion fermée") == true)) {
                    connected = false; lost = true; recording = false
                    player?.release(); player = null
                }
            }
        }

        fun stopPlayer() { player?.release(); player = null }
        fun startPlayer() {
            stopPlayer()
            player = ExoPlayer.Builder(ctx).build().apply {
                setMediaSource(RtspMediaSource.Factory().setTimeoutMs(8000)
                    .createMediaSource(MediaItem.fromUri(CameraClient.RTSP)))
                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        status = "Aperçu : erreur ${error.errorCodeName} ${error.cause?.message ?: ""}"
                    }
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_READY) status = "Aperçu en cours"
                    }
                })
                prepare(); playWhenReady = true
            }
        }
        DisposableEffect(Unit) { onDispose { player?.release() } }

        // L'écran reste allumé seulement tant que la caméra est connectée.
        LaunchedEffect(connected) {
            if (connected) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        LaunchedEffect(recording) {
            recSeconds = 0
            while (recording) { delay(1000); recSeconds++ }
        }

        // Relit les réglages et les options autorisées (à appeler hors du fil principal).
        suspend fun refresh() {
            val m = cam.readAll()
            all = m
            optVideo = cam.optionsOf("video_resolution")
            optPhoto = cam.optionsOf("photo_size")
            optFov = if (m.containsKey("fov")) cam.optionsOf("fov") else emptyList()
            recording = m["app_status"] == "record"
        }

        // Change un réglage, vérifie que la caméra l'a bien pris, puis relit les options.
        fun applySetting(label: String, key: String, value: String) = run(label) {
            val wasPreviewing = player != null
            cam.setSetting(key, value)
            withContext(Dispatchers.Main) { stopPlayer() }   // le flux est interrompu par le changement
            refresh()
            if (wasPreviewing) {                              // on relance l'aperçu automatiquement
                try { cam.startPreview() } catch (_: Exception) {}
                Thread.sleep(1500)
                withContext(Dispatchers.Main) { startPlayer() }
            }
            if (all[key] != value) throw Exception("la caméra indique « ${all[key]} »")
        }

        fun connect() = run("Connexion") {
            if (!CameraClient.bindToWifi(ctx)) throw Exception("WiFi introuvable")
            cam.connect(); connected = true; lost = false
            try { cam.syncClock() } catch (_: Exception) {}
            refresh()
            battery = cam.readBattery()
        }

        fun togglePreview() {
            if (player == null) run("Aperçu") {
                try { cam.startPreview() } catch (e: Exception) { status = "Aperçu : commande ignorée (${e.message})" }
                Thread.sleep(1500)
                withContext(Dispatchers.Main) { startPlayer() }
            } else stopPlayer()
        }

        fun takePhoto() {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            run("Photo") {
                val path = cam.takePhoto() ?: throw Exception("photo déclenchée, mais chemin non reçu")
                val b = cam.fetchBytes(path)
                photo = BitmapFactory.decodeByteArray(b, 0, b.size, BitmapFactory.Options().apply { inSampleSize = 4 })
                files = emptyList()   // la galerie sera relue à la prochaine visite
            }
        }

        fun toggleRecording() {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            run(if (recording) "Arrêt vidéo" else "Début vidéo") {
                if (recording) cam.stopRecording() else cam.startRecording()
                recording = !recording
                files = emptyList()
            }
        }

        // Enregistre un fichier de la caméra dans la galerie du téléphone, avec progression.
        fun saveToPhone(path: String) = run("Téléchargement") {
            cam.download(ctx, path) { done, total ->
                status = if (total > 0) "Téléchargement… ${100 * done / total} %"
                         else "Téléchargement… ${done / 1_000_000} Mo"
            }
        }

        fun loadFiles() = run("Liste des fichiers") { files = cam.listFiles() }

        LaunchedEffect(tab, connected) {
            if (tab == 1 && connected && files.isEmpty()) loadFiles()
        }

        // ---------------- Éléments de l'écran Caméra ----------------
        @Composable
        fun ShutterButton() {
            Box(
                Modifier.size(88.dp).clip(CircleShape)
                    .border(4.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    .semantics { contentDescription = "Prendre une photo" }
                    .clickable { takePhoto() }.padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier.fillMaxSize().clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) { Text("📷", fontSize = 28.sp) }
            }
        }

        @Composable
        fun VideoButton() {
            Box(
                Modifier.size(64.dp).clip(CircleShape)
                    .background(if (recording) Color(0xFFD32F2F) else MaterialTheme.colorScheme.tertiary)
                    .semantics { contentDescription = if (recording) "Arrêter la vidéo" else "Démarrer la vidéo" }
                    .clickable { toggleRecording() },
                contentAlignment = Alignment.Center
            ) { Text(if (recording) "⏹" else "🎬", fontSize = 24.sp) }
        }

        @Composable
        fun LastPhotoButton() {
            val b = photo
            Box(
                Modifier.size(64.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .semantics { contentDescription = "Dernière photo ou galerie" }
                    .clickable { if (cam.lastPhotoPath != null) viewing = cam.lastPhotoPath else tab = 1 },
                contentAlignment = Alignment.Center
            ) {
                if (b != null) Image(b.asImageBitmap(), "Dernière photo", Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop)
                else Text("🖼", fontSize = 24.sp)
            }
        }

        @Composable
        fun RecPill() {
            if (recording) Pill("● REC ${mmss(recSeconds)}", Color(0xFFD32F2F), Color.White)
        }

        @Composable
        fun CameraTab() {
            val p = player
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Bandeau
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .background(Brush.horizontalGradient(listOf(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.tertiaryContainer)))
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Column {
                        Text("Mouette", style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(if (connected) "● Caméra connectée" else "○ Non connectée",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("La télécommande des caméras Yi", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }

                if (!connected) {
                    Card(
                        Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(if (lost) "⚠️" else "📡", fontSize = 44.sp)
                            Text(if (lost) "Connexion perdue" else "Connecte-toi à ta caméra",
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(if (lost) "La caméra ne répond plus (éteinte, trop loin, WiFi coupé ?).\nVérifie qu'elle est allumée et que le téléphone est sur son WiFi, puis reconnecte-toi."
                                 else "1. Allume la caméra et son WiFi\n2. Connecte le téléphone au réseau YDXJ_…\n3. Touche Connecter",
                                style = MaterialTheme.typography.bodyMedium)
                            Button(onClick = { connect() }, Modifier.fillMaxWidth().height(52.dp)) {
                                Text(if (lost) "Reconnecter" else "Connecter", fontSize = 16.sp)
                            }
                        }
                    }
                } else {
                    // Pastilles d'état
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        battery?.let { Pill("🔋 $it %", MaterialTheme.colorScheme.secondaryContainer,
                            MaterialTheme.colorScheme.onSecondaryContainer) }
                        if (all["sd_card_status"] == "insert") Pill("💾 Carte SD",
                            MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                        if (all["warp_enable"] == "on") Pill("🔍 Fish-eye corrigé",
                            MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    }

                    // Aperçu
                    Card(
                        Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Black)
                    ) {
                        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f), contentAlignment = Alignment.Center) {
                            if (p != null) {
                                PreviewBox(p, Modifier.fillMaxSize())
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("🎥", fontSize = 36.sp)
                                    Button(onClick = { togglePreview() }) { Text("▶ Lancer l'aperçu") }
                                }
                            }
                            Box(Modifier.align(Alignment.TopStart).padding(10.dp)) { RecPill() }
                            if (p != null) {
                                Box(
                                    Modifier.align(Alignment.TopEnd).padding(10.dp)
                                        .clip(RoundedCornerShape(50)).background(Color(0x99000000))
                                        .clickable { togglePreview() }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) { Text("⏸ Masquer", color = Color.White, fontSize = 12.sp) }
                            }
                        }
                    }

                    // Résumé des réglages
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        all["video_resolution"]?.let { Pill("🎞 ${shortVideo(it)}",
                            MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant) }
                        all["photo_size"]?.let { Pill("📷 ${shortPhoto(it)}",
                            MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant) }
                    }

                    // Déclenchement
                    Row(
                        Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
                    ) {
                        LastPhotoButton(); ShutterButton(); VideoButton()
                    }
                }

                Text(status, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // ---------------- Écran Galerie ----------------
        @Composable
        fun GalleryTab() {
            val shown = files.filter {
                when (filter) {
                    "photo" -> !CameraClient.isVideo(it)
                    "video" -> CameraClient.isVideo(it)
                    else -> true
                }
            }
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Galerie", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        if (connected) Text("${shown.size} fichier(s) · récents en premier",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (connected) TextButton(onClick = { loadFiles() }) { Text("Actualiser") }
                }
                if (!connected) {
                    Text("Connectez la caméra (onglet Caméra) pour voir ses photos et vidéos.")
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("all" to "Tout", "photo" to "📷 Photos", "video" to "🎬 Vidéos").forEach { (k, l) ->
                            if (filter == k) FilledTonalButton(onClick = { filter = k }) { Text(l) }
                            else OutlinedButton(onClick = { filter = k }) { Text(l) }
                        }
                    }
                    if (shown.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Aucun fichier à afficher.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(110.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(shown, key = { it }) { f ->
                                Tile(f, { path -> cam.thumbnail(ctx, path) }, { viewing = f })
                            }
                        }
                    }
                }
            }
        }

        // ---------------- Panneau « Image » ----------------
        @Composable
        fun ImagePanel() {
            val dewarpOff = all["dewarp_support_status"] == "off"
            SectionCard("Image") {
                if (optVideo.isNotEmpty()) {
                    SettingRow("Résolution vidéo", prettyVideo(all["video_resolution"] ?: "—"), !recording) { dialog = "video" }
                }
                if (optPhoto.isNotEmpty()) {
                    SettingRow("Taille de photo", prettyPhoto(all["photo_size"] ?: "—"), !recording) { dialog = "photo" }
                }
                if (all.containsKey("fov")) {
                    Text("Largeur de plan (vidéo)", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                    val known = listOf("wide", "medium", "narrow")
                    val choices = known + optFov.filter { it !in known }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        choices.forEach { v ->
                            val ok = v in optFov && !recording
                            if (all["fov"] == v) {
                                FilledTonalButton(onClick = {}, enabled = ok, modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp)) { Text(fovLabel(v)) }
                            } else {
                                OutlinedButton(onClick = { applySetting("Largeur de plan", "fov", v) }, enabled = ok,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp)) { Text(fovLabel(v)) }
                            }
                        }
                    }
                    Text("La caméra propose actuellement : " +
                        (if (optFov.isEmpty()) "—" else optFov.joinToString(", ") { fovLabel(it) }) +
                        ". Moyen et étroit n'apparaissent qu'à certaines résolutions. L'aperçu redémarre tout seul après un changement.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Correction fish-eye", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (dewarpOff) "Non disponible avec les réglages actuels (signalé par la caméra)"
                            else "Redresse l'image grand-angle",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = all["warp_enable"] == "on", enabled = !recording,
                        onCheckedChange = { want ->
                            applySetting("Correction fish-eye", "warp_enable", if (want) "on" else "off")
                        })
                }
            }
        }

        // ---------------- Écran Réglages ----------------
        @Composable
        fun SettingsTab() {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Réglages", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (connected) ImagePanel()
                else Text("Connectez la caméra (onglet Caméra) pour régler l'image.")
                SectionCard("Connexion") {
                    Text(status, style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { connect() }) { Text(if (connected) "Reconnecter" else "Connecter") }
                        if (connected) OutlinedButton(onClick = { run("Diagnostic") { info = cam.diagnostic() } }) {
                            Text("Diagnostic")
                        }
                    }
                    if (info.isNotEmpty()) SelectionContainer { Text(info, fontSize = 10.sp) }
                }
                SectionCard("À propos") {
                    val version = try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName } catch (_: Exception) { "" }
                    Text("Mouette $version — télécommande non officielle pour caméras Yi, sans lien avec YI Technology. " +
                        "Testée avec la Yi Action et la Yi 4K.", style = MaterialTheme.typography.bodySmall)
                    Text("Aucune donnée n'est collectée ni envoyée : tout reste entre votre téléphone et la caméra. " +
                        "Photos et vidéos enregistrées : Images/Mouette et Films/Mouette.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // ---------------- Fenêtres ----------------
        when (dialog) {
            "video" -> ChoiceDialog("Résolution vidéo", optVideo, all["video_resolution"],
                { prettyVideo(it) }, { v -> dialog = null; applySetting("Résolution vidéo", "video_resolution", v) },
                { dialog = null })
            "photo" -> ChoiceDialog("Taille de photo", optPhoto, all["photo_size"],
                { prettyPhoto(it) }, { v -> dialog = null; applySetting("Taille de photo", "photo_size", v) },
                { dialog = null })
            else -> {}
        }
        viewing?.let { path ->
            Viewer(path, { saveToPhone(path) }, { viewing = null })
        }

        // ---------------- Disposition générale ----------------
        val p = player
        if (landscape && connected && p != null && tab == 0) {
            // Paysage : aperçu plein écran à gauche, commandes à droite
            Row(Modifier.fillMaxSize().systemBarsPadding().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PreviewBox(p, Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(170.dp).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RecPill()
                    battery?.let { Pill("🔋 $it %", MaterialTheme.colorScheme.secondaryContainer,
                        MaterialTheme.colorScheme.onSecondaryContainer) }
                    ShutterButton()
                    VideoButton()
                    OutlinedButton(onClick = { togglePreview() }) { Text("⏸ Masquer") }
                    Text(status, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                        listOf("Caméra" to "📷", "Galerie" to "🖼", "Réglages" to "⚙").forEachIndexed { i, (label, emoji) ->
                            NavigationBarItem(
                                selected = tab == i, onClick = { tab = i },
                                icon = { Text(emoji, fontSize = 22.sp) },
                                label = { Text(label) })
                        }
                    }
                }
            ) { pad ->
                Box(Modifier.padding(pad).fillMaxSize()) {
                    when (tab) {
                        0 -> CameraTab()
                        1 -> GalleryTab()
                        else -> SettingsTab()
                    }
                }
            }
        }
    }
}
