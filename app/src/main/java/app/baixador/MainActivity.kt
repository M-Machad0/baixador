package app.baixador

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppTheme { Screen() } }
    }
}

@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    // Android 12+ (todo S24/S25): cores do Material You, puxadas do papel de parede.
    val scheme = when {
        android.os.Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Baixador", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                "Cole o link de um post do X ou de um vídeo do YouTube.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (s.initError != null) {
                ErrorCard(s.initError!!)
                return@Column
            }

            OutlinedTextField(
                value = s.url,
                onValueChange = vm::onUrlChange,
                label = { Text("Link") },
                placeholder = { Text("https://x.com/... ou https://youtu.be/...") },
                singleLine = true,
                enabled = !s.downloading,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = { vm.analyze() }),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        clipboard.getText()?.text?.trim()?.let {
                            vm.onUrlChange(it)
                            vm.analyze()
                        }
                    },
                    enabled = s.ready && !busy,
                    modifier = Modifier.weight(1f),
                ) { Text("Colar") }
                Button(
                    onClick = vm::analyze,
                    enabled = s.ready && !busy && s.url.isNotBlank(),
                    modifier = Modifier.weight(1f),
                ) { Text("Buscar") }
            }

            if (!s.ready) LoadingRow("Preparando o app (só demora na primeira vez)…")
            if (s.analyzing) LoadingRow("Buscando o vídeo…")

            s.info?.let { info ->
                InfoCard(info)

                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    Mode.entries.forEachIndexed { i, m ->
                        SegmentedButton(
                            selected = s.mode == m,
                            onClick = { vm.setMode(m) },
                            enabled = !s.downloading,
                            shape = SegmentedButtonDefaults.itemShape(i, Mode.entries.size),
                        ) { Text(m.label) }
                    }
                }

                when (s.mode) {
                    Mode.VIDEO -> {
                        Label("Qualidade")
                        if (info.heights.isEmpty()) {
                            Text("Melhor disponível", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                info.heights.forEach { h ->
                                    FilterChip(
                                        selected = s.height == h,
                                        onClick = { vm.setHeight(h) },
                                        enabled = !s.downloading,
                                        label = { Text(qualityLabel(h)) },
                                    )
                                }
                            }
                        }
                    }

                    Mode.AUDIO -> {
                        Label("Formato")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AudioFormat.entries.forEach { f ->
                                FilterChip(
                                    selected = s.audioFormat == f,
                                    onClick = { vm.setAudioFormat(f) },
                                    enabled = !s.downloading,
                                    label = { Text(f.label) },
                                )
                            }
                        }
                        Text(
                            "MP3 toca em tudo. M4A tem qualidade um pouco melhor e é mais rápido.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Mode.GIF -> {
                        Label("Trecho")
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = s.gifStart,
                                onValueChange = vm::setGifStart,
                                label = { Text("Início (s ou m:ss)") },
                                singleLine = true,
                                enabled = !s.downloading,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = s.gifDuration,
                                onValueChange = vm::setGifDuration,
                                label = { Text("Duração (s)") },
                                singleLine = true,
                                enabled = !s.downloading,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Label("Largura")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(320, 480, 720).forEach { w ->
                                FilterChip(
                                    selected = s.gifWidth == w,
                                    onClick = { vm.setGifWidth(w) },
                                    enabled = !s.downloading,
                                    label = { Text("$w px") },
                                )
                            }
                        }
                        Label("Fluidez")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(10, 15, 20).forEach { f ->
                                FilterChip(
                                    selected = s.gifFps == f,
                                    onClick = { vm.setGifFps(f) },
                                    enabled = !s.downloading,
                                    label = { Text("$f fps") },
                                )
                            }
                        }
                        Text(
                            "GIF pesa bastante: 480 px e até 10 s é um bom equilíbrio.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (s.downloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(
                            progress = { s.progress / 100f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            s.progressLine,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        OutlinedButton(onClick = vm::cancel, modifier = Modifier.fillMaxWidth()) { Text("Cancelar") }
                    }
                } else {
                    Button(
                        onClick = vm::download,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) { Text("Baixar ${s.mode.label.lowercase()}") }
                }
            }

            s.error?.let { ErrorCard(it) }

            s.message?.let { msg ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(msg, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        s.savedUri?.let { uri ->
                            TextButton(onClick = {
                                val intent = Intent(Intent.ACTION_VIEW)
                                    .setDataAndType(uri, MediaSaver.mimeOf(ctx, uri))
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                runCatching { ctx.startActivity(intent) }
                            }) { Text("Abrir") }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Motor: yt-dlp ${s.ytdlpVersion ?: "…"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (s.updating) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    TextButton(onClick = { vm.updateYtdlp() }, enabled = s.ready && !s.downloading) {
                        Text("Atualizar motor")
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoCard(info: MediaInfo) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (info.thumbnail != null) {
                AsyncImage(
                    model = info.thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 112.dp, height = 63.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(info.title, style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                val sub = listOfNotNull(info.uploader, info.durationSec.takeIf { it > 0 }?.let(::formatDuration))
                if (sub.isNotEmpty()) {
                    Text(
                        sub.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorCard(text: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun LoadingRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

private fun qualityLabel(h: Int) = when {
    h >= 2160 -> "4K"
    h >= 1440 -> "1440p"
    else -> "${h}p"
}

private fun formatDuration(sec: Int): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
