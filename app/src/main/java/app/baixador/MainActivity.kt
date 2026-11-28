package app.baixador

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { InBaixadorTheme { Screen() } }
    }
}

private val CardShape = RoundedCornerShape(24.dp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Screen(vm: MainViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val ctx = LocalContext.current
    val view = LocalView.current
    val busy = s.analyzing || s.downloading

    // Mantém a tela acesa durante o download, para o Android não pausar o app no meio.
    SideEffect { view.keepScreenOn = s.downloading }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Header()

            Column(
                Modifier
                    .padding(horizontal = 18.dp)
                    .padding(top = 0.dp, bottom = 24.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (s.initError != null) {
                    Banner(s.initError!!, isError = true)
                    return@Column
                }

                // ---------- Link ----------
                AppCard(Modifier.offset(y = (-36).dp)) {
                    OutlinedTextField(
                        value = s.url,
                        onValueChange = vm::onUrlChange,
                        placeholder = { Text("Cole o link do X ou YouTube") },
                        singleLine = true,
                        enabled = !s.downloading,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                        trailingIcon = if (s.url.isNotEmpty() && !s.downloading) {
                            {
                                Icon(
                                    painterResource(R.drawable.ic_close), "Limpar",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp).clip(CircleShape).clickable { vm.onUrlChange("") },
                                )
                            }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { vm.analyze() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    platformOf(s.url)?.let { p ->
                        Spacer(Modifier.height(10.dp))
                        Pill(p.label, p.color, Color.White)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SoftButton(
                            text = "Colar",
                            icon = R.drawable.ic_paste,
                            enabled = s.ready && !busy,
                            modifier = Modifier.weight(1f),
                        ) {
                            clipboard.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }?.let {
                                vm.onUrlChange(it)
                                vm.analyze()
                            }
                        }
                        GradientButton(
                            text = "Buscar",
                            icon = R.drawable.ic_search,
                            enabled = s.ready && !busy && s.url.isNotBlank(),
                            modifier = Modifier.weight(1f),
                            onClick = vm::analyze,
                        )
                    }
                    if (!s.ready) {
                        Spacer(Modifier.height(14.dp))
                        LoadingRow("Preparando tudo (só demora na primeira vez)…")
                    }
                    if (s.analyzing) {
                        Spacer(Modifier.height(14.dp))
                        LoadingRow("Procurando o vídeo…")
                    }
                }

                Column(Modifier.offset(y = (-36).dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    AnimatedVisibility(s.info != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                        val info = s.info ?: return@AnimatedVisibility
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Preview(info, platformOf(s.url))

                            // ---------- Modo ----------
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ModeTile(Mode.VIDEO, R.drawable.ic_video, "MP4", s.mode, !s.downloading, vm::setMode, Modifier.weight(1f))
                                ModeTile(Mode.AUDIO, R.drawable.ic_audio, "MP3 · M4A", s.mode, !s.downloading, vm::setMode, Modifier.weight(1f))
                                ModeTile(Mode.GIF, R.drawable.ic_gif, "Animado", s.mode, !s.downloading, vm::setMode, Modifier.weight(1f))
                            }

                            // ---------- Opções ----------
                            AppCard {
                                when (s.mode) {
                                    Mode.VIDEO -> {
                                        Section("QUALIDADE")
                                        if (info.heights.isEmpty()) {
                                            Text("Melhor disponível", style = MaterialTheme.typography.bodyMedium)
                                        } else {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                info.heights.forEach { h ->
                                                    Choice(qualityLabel(h), s.height == h, !s.downloading, badge = qualityBadge(h)) { vm.setHeight(h) }
                                                }
                                            }
                                        }
                                    }

                                    Mode.AUDIO -> {
                                        Section("FORMATO")
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            AudioFormat.entries.forEach { f ->
                                                Choice(f.label, s.audioFormat == f, !s.downloading) { vm.setAudioFormat(f) }
                                            }
                                        }
                                        Hint("MP3 toca em tudo. M4A tem qualidade um pouco melhor e sai mais rápido.")
                                    }

                                    Mode.GIF -> {
                                        Section("TRECHO")
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            SmallField(s.gifStart, vm::setGifStart, "Início", "ex.: 1:15", !s.downloading, Modifier.weight(1f))
                                            SmallField(s.gifDuration, vm::setGifDuration, "Duração (s)", "até 30", !s.downloading, Modifier.weight(1f))
                                        }
                                        Spacer(Modifier.height(16.dp))
                                        Section("TAMANHO")
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf(320 to "P", 480 to "M", 720 to "G").forEach { (w, tag) ->
                                                Choice("$tag · ${w}px", s.gifWidth == w, !s.downloading) { vm.setGifWidth(w) }
                                            }
                                        }
                                        Spacer(Modifier.height(16.dp))
                                        Section("FLUIDEZ")
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf(10, 15, 20).forEach { f ->
                                                Choice("$f fps", s.gifFps == f, !s.downloading) { vm.setGifFps(f) }
                                            }
                                        }
                                        Hint("GIF pesa bastante: tamanho M e até 10 s é o ponto ideal.")
                                    }
                                }
                            }

                            // ---------- Baixar / progresso ----------
                            if (s.downloading) {
                                ProgressCard(s.progress, s.progressLine, vm::cancel)
                            } else {
                                GradientButton(
                                    text = "Baixar ${s.mode.label.lowercase()}",
                                    icon = R.drawable.ic_download,
                                    enabled = !busy,
                                    height = 60.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = vm::download,
                                )
                            }
                        }
                    }

                    s.error?.let { Banner(it, isError = true) }

                    s.message?.let { msg ->
                        if (s.savedUri != null) SuccessCard(msg, s.savedUri!!, ctx) else Banner(msg, isError = false)
                    }

                    // ---------- Rodapé ----------
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            "motor yt-dlp ${s.ytdlpVersion ?: "…"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text("  ·  ", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        if (s.updating) {
                            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Text(
                                "atualizar",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(enabled = s.ready && !s.downloading) { vm.updateYtdlp() }
                                    .padding(4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

// ======================= Peças da tela =======================

@Composable
private fun Header() {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
            .background(BrandGradient),
    ) {
        // Bolhas decorativas
        Box(
            Modifier.size(180.dp).offset(x = 240.dp, y = (-50).dp)
                .clip(CircleShape).background(Color.White.copy(alpha = 0.10f)),
        )
        Box(
            Modifier.size(90.dp).offset(x = (-30).dp, y = 110.dp)
                .clip(CircleShape).background(Color.White.copy(alpha = 0.08f)),
        )
        Column(
            Modifier
                .statusBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 64.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_download), null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text("InBaixador", style = MaterialTheme.typography.displaySmall, color = Color.White)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Vídeo, áudio e GIF do X e do YouTube,\ndireto na sua galeria.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.88f),
            )
        }
    }
}

@Composable
private fun AppCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = modifier
            .fillMaxWidth()
            .shadow(18.dp, CardShape, ambientColor = Violet.copy(alpha = 0.25f), spotColor = Violet.copy(alpha = 0.25f)),
    ) {
        Column(Modifier.padding(18.dp)) { content() }
    }
}

@Composable
private fun Preview(info: MediaInfo, platform: Platform?) {
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .shadow(18.dp, CardShape, ambientColor = Violet.copy(alpha = 0.3f), spotColor = Violet.copy(alpha = 0.3f))
            .clip(CardShape)
            .background(BrandGradient),
    ) {
        if (info.thumbnail != null) {
            AsyncImage(
                model = info.thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // Escurece a parte de baixo para o título ficar legível.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f)),
            ),
        )
        Row(Modifier.padding(12.dp).align(Alignment.TopStart), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            platform?.let { Pill(it.label, it.color, Color.White) }
        }
        if (info.durationSec > 0) {
            Pill(
                formatDuration(info.durationSec), Color.Black.copy(alpha = 0.6f), Color.White,
                Modifier.padding(12.dp).align(Alignment.TopEnd),
            )
        }
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            Text(
                info.title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            info.uploader?.let {
                Text(it, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ModeTile(
    mode: Mode,
    @DrawableRes icon: Int,
    subtitle: String,
    selected: Mode,
    enabled: Boolean,
    onSelect: (Mode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSel = mode == selected
    val shape = RoundedCornerShape(20.dp)
    val content by animateColorAsState(
        if (isSel) Color.White else MaterialTheme.colorScheme.onSurface, label = "tile",
    )
    Box(
        modifier
            .height(96.dp)
            .then(if (isSel) Modifier.shadow(12.dp, shape, spotColor = Pink.copy(alpha = 0.5f)) else Modifier)
            .clip(shape)
            .then(
                if (isSel) Modifier.background(BrandGradient)
                else Modifier
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), shape),
            )
            .clickable(enabled = enabled) { onSelect(mode) }
            .alpha(if (enabled || isSel) 1f else 0.5f),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(painterResource(icon), null, tint = if (isSel) Color.White else MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(6.dp))
            Text(mode.label, color = content, style = MaterialTheme.typography.labelLarge)
            Text(subtitle, color = content.copy(alpha = 0.7f), fontSize = 11.sp)
        }
    }
}

@Composable
private fun Choice(text: String, selected: Boolean, enabled: Boolean, badge: String? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .clip(shape)
            .then(
                if (selected) Modifier.background(BrandGradientHorizontal)
                else Modifier
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), shape),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge,
        )
        badge?.let {
            Spacer(Modifier.width(6.dp))
            Text(
                it,
                color = if (selected) Color.White else MaterialTheme.colorScheme.primary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (selected) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun SmallField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    placeholder: String,
    enabled: Boolean,
    modifier: Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
private fun GradientButton(
    text: String,
    @DrawableRes icon: Int?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 52.dp,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .height(height)
            .then(if (enabled) Modifier.shadow(14.dp, shape, spotColor = Pink.copy(alpha = 0.6f)) else Modifier)
            .clip(shape)
            .background(BrandGradientHorizontal)
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            icon?.let {
                Icon(painterResource(it), null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun SoftButton(
    text: String,
    @DrawableRes icon: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier
            .height(52.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.5f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun ProgressCard(progress: Float, line: String, onCancel: () -> Unit) {
    val animated by animateFloatAsState(progress / 100f, label = "progress")
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { 1f },
                    modifier = Modifier.size(72.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    strokeWidth = 7.dp,
                )
                CircularProgressIndicator(
                    progress = { animated },
                    modifier = Modifier.size(72.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 7.dp,
                    strokeCap = StrokeCap.Round,
                    trackColor = Color.Transparent,
                )
                Text("${progress.toInt()}%", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Baixando…", style = MaterialTheme.typography.titleMedium)
                Text(
                    line,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Icon(painterResource(R.drawable.ic_close), null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Cancelar")
        }
    }
}

@Composable
private fun SuccessCard(message: String, uri: Uri, ctx: Context) {
    AppCard {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(56.dp).clip(CircleShape).background(Success.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(Success),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_check), null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("Pronto!", style = MaterialTheme.typography.titleLarge)
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("Abrir", R.drawable.ic_open, true, Modifier.weight(1f)) {
                    val intent = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, MediaSaver.mimeOf(ctx, uri))
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    runCatching { ctx.startActivity(intent) }
                }
                GradientButton("Enviar", R.drawable.ic_share, true, Modifier.weight(1f)) {
                    val send = Intent(Intent.ACTION_SEND)
                        .setType(MediaSaver.mimeOf(ctx, uri))
                        .putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    runCatching { ctx.startActivity(Intent.createChooser(send, "Enviar para…")) }
                }
            }
        }
    }
}

@Composable
private fun Banner(text: String, isError: Boolean) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text,
            color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun Pill(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        color = fg,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun LoadingRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Section(text: String) {
    Text(text, style = SectionTitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun Hint(text: String) {
    Spacer(Modifier.height(12.dp))
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

// ======================= Utilitários =======================

private enum class Platform(val label: String, val color: Color) {
    X("𝕏  X / Twitter", Color(0xFF111111)),
    YOUTUBE("▶  YouTube", Color(0xFFE11D2A)),
}

private fun platformOf(url: String): Platform? {
    val u = url.lowercase()
    return when {
        "youtube.com" in u || "youtu.be" in u -> Platform.YOUTUBE
        "x.com" in u || "twitter.com" in u -> Platform.X
        else -> null
    }
}

private fun qualityLabel(h: Int) = when {
    h >= 2160 -> "4K"
    h >= 1440 -> "1440p"
    else -> "${h}p"
}

private fun qualityBadge(h: Int) = when {
    h >= 2160 -> "UHD"
    h >= 1440 -> "QHD"
    h >= 1080 -> "HD"
    else -> null
}

private fun formatDuration(sec: Int): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
