package com.arabaradyosu.ui

import android.annotation.SuppressLint
import android.app.Application
import android.content.Intent
import android.speech.RecognizerIntent
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.arabaradyosu.data.SettingsStore
import com.arabaradyosu.data.YouTubeApi
import com.arabaradyosu.data.YtVideo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class YtState(
    val query: String = "",
    val results: List<YtVideo> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val currentIndex: Int = -1,
    val playing: Boolean = false,
) {
    val current: YtVideo? get() = results.getOrNull(currentIndex)
}

class YouTubeViewModel(private val app: Application) : AndroidViewModel(app) {
    private val _s = MutableStateFlow(YtState())
    val state = _s.asStateFlow()

    fun setQuery(q: String) = _s.update { it.copy(query = q) }

    fun search(q: String = _s.value.query) {
        val text = q.trim()
        if (text.isEmpty()) return
        val key = SettingsStore.current(app).youtubeKey
        if (key.isBlank()) {
            _s.update { it.copy(error = "Önce YouTube API anahtarını girin.") }
            return
        }
        _s.update { it.copy(query = text, loading = true, error = null) }
        viewModelScope.launch {
            try {
                val list = YouTubeApi.search(app, key, text)
                _s.update {
                    it.copy(
                        results = list, loading = false, currentIndex = -1,
                        error = if (list.isEmpty()) "Sonuç bulunamadı." else null,
                    )
                }
            } catch (e: Exception) {
                _s.update { it.copy(loading = false, error = e.message ?: "Arama yapılamadı.") }
            }
        }
    }

    fun select(index: Int) = _s.update { it.copy(currentIndex = index) }
    fun next() = _s.update { if (it.results.isEmpty()) it else it.copy(currentIndex = (it.currentIndex + 1) % it.results.size) }
    fun prev() = _s.update {
        if (it.results.isEmpty()) it else it.copy(currentIndex = (it.currentIndex - 1 + it.results.size) % it.results.size)
    }
    fun setPlaying(p: Boolean) = _s.update { it.copy(playing = p) }
    fun close() = _s.update { it.copy(currentIndex = -1, playing = false) }
}

/** Resmi YouTube IFrame oynatıcısını taşıyan küçük köprü. */
private class YtBridge(val onState: (Int) -> Unit, val onError: (Int) -> Unit) {
    @JavascriptInterface fun state(s: Int) = onState(s)
    @JavascriptInterface fun error(e: Int) = onError(e)
}

private fun playerHtml(videoId: String) = """
<!DOCTYPE html><html><head>
<meta name="viewport" content="width=device-width, initial-scale=1">
<style>html,body{margin:0;padding:0;background:#000;height:100%;overflow:hidden}#p{position:absolute;inset:0;width:100%;height:100%}</style>
</head><body><div id="p"></div>
<script src="https://www.youtube.com/iframe_api"></script>
<script>
var player;
function onYouTubeIframeAPIReady(){
  player = new YT.Player('p', {
    width:'100%', height:'100%', videoId:'$videoId',
    playerVars:{autoplay:1, playsinline:1, rel:0, modestbranding:1, origin:'https://com.arabaradyosu'},
    events:{
      onReady:function(e){ e.target.playVideo(); },
      onStateChange:function(e){ Android.state(e.data); },
      onError:function(e){ Android.error(e.data); }
    }
  });
}
function load(id){ if(player && player.loadVideoById){ player.loadVideoById(id); } }
function pause(){ if(player && player.pauseVideo){ player.pauseVideo(); } }
function play(){ if(player && player.playVideo){ player.playVideo(); } }
</script></body></html>
""".trimIndent()

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun YouTubePanel(radioPlaying: Boolean, compact: Boolean, onStartPlaying: () -> Unit) {
    val yt: YouTubeViewModel = viewModel()
    val s by yt.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val settings by remember { SettingsStore.get(context) }.collectAsStateWithLifecycle()
    val t = LocalRadioTheme.current

    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val text = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!text.isNullOrBlank()) yt.search(text)
    }
    fun startVoice() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Şarkı veya sanatçı söyleyin")
        runCatching { voice.launch(i) }.onFailure {
            Toast.makeText(context, "Bu cihazda sesli arama yok (Google uygulaması gerekli).", Toast.LENGTH_LONG).show()
        }
    }

    if (settings.youtubeKey.isBlank()) {
        YouTubeKeySetup()
        return
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = s.query,
                onValueChange = yt::setQuery,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("Şarkı veya sanatçı ara", maxLines = 1) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { yt.search() }),
            )
            Spacer(Modifier.width(8.dp))
            ThemedKnob(Icons.Filled.Mic, "Sesle ara", 52, ::startVoice, highlight = true)
        }

        s.current?.let { video ->
            YouTubePlayer(
                video = video,
                radioPlaying = radioPlaying,
                height = if (compact) 200.dp else 220.dp,
                onPlayingChanged = { playing ->
                    yt.setPlaying(playing)
                    if (playing) onStartPlaying()
                },
                onEnded = yt::next,
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        video.title, color = t.lcdText, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                        maxLines = 1, modifier = Modifier.basicMarquee(),
                    )
                    Text(video.channel, color = t.onBgDim, fontSize = 12.sp, maxLines = 1)
                }
                ThemedKnob(Icons.Filled.SkipPrevious, "Önceki şarkı", 44, yt::prev)
                Spacer(Modifier.width(8.dp))
                ThemedKnob(
                    if (s.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    if (s.playing) "Duraklat" else "Çal",
                    52,
                    { YtCommands.send(if (s.playing) "pause()" else "play()") },
                    highlight = true,
                )
                Spacer(Modifier.width(8.dp))
                ThemedKnob(Icons.Filled.SkipNext, "Sonraki şarkı", 44, yt::next)
                IconButton(onClick = yt::close) {
                    Icon(Icons.Filled.Close, contentDescription = "Oynatıcıyı kapat", tint = t.onBgDim)
                }
            }
        }

        Box(Modifier.fillMaxSize()) {
            when {
                s.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = t.accent)
                s.error != null && s.results.isEmpty() -> Text(
                    s.error ?: "", color = t.onBgDim,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
                s.results.isEmpty() -> Text(
                    "Yukarıya şarkı ya da sanatçı adı yazın veya mikrofon tuşuna basıp söyleyin.",
                    color = t.onBgDim,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(s.results, key = { _, v -> v.id }) { i, v ->
                        val cur = i == s.currentIndex
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(if (cur) t.accent.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable { yt.select(i) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = v.thumb.ifBlank { null },
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 80.dp, height = 45.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF2A2D33)),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    v.title, color = if (cur) t.accent else t.onBg,
                                    fontWeight = if (cur) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                                Text(v.channel, color = t.onBgDim, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Oynatıcıya komut göndermek için (çal / duraklat). */
private object YtCommands {
    var webView: WebView? = null
    fun send(js: String) {
        webView?.post { webView?.evaluateJavascript(js, null) }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YouTubePlayer(
    video: YtVideo,
    radioPlaying: Boolean,
    height: androidx.compose.ui.unit.Dp,
    onPlayingChanged: (Boolean) -> Unit,
    onEnded: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var loadedId by remember { mutableStateOf<String?>(null) }
    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            webChromeClient = WebChromeClient()
            setBackgroundColor(android.graphics.Color.BLACK)
            addJavascriptInterface(
                YtBridge(
                    onState = { st ->
                        post {
                            when (st) {
                                1 -> onPlayingChanged(true)       // çalıyor
                                2, -1, 5 -> onPlayingChanged(false)
                                0 -> { onPlayingChanged(false); onEnded() } // bitti → sıradaki
                            }
                        }
                    },
                    onError = { post { onEnded() } }, // gömülemeyen video → sıradaki
                ),
                "Android",
            )
        }
    }

    LaunchedEffect(video.id) {
        if (loadedId == null) {
            webView.loadDataWithBaseURL("https://com.arabaradyosu/", playerHtml(video.id), "text/html", "utf-8", null)
        } else if (loadedId != video.id) {
            webView.evaluateJavascript("load('${video.id}')", null)
        }
        loadedId = video.id
    }

    // Radyo çalmaya başlarsa YouTube'u duraklat.
    LaunchedEffect(radioPlaying) {
        if (radioPlaying) webView.evaluateJavascript("pause()", null)
    }

    // YouTube kuralı: uygulama ekrandan çıkınca oynatma durur.
    DisposableEffect(lifecycle) {
        YtCommands.webView = webView
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_STOP -> {
                    webView.evaluateJavascript("pause()", null)
                    webView.onPause()
                }
                Lifecycle.Event.ON_START -> webView.onResume()
                else -> {}
            }
        }
        lifecycle.addObserver(obs)
        onDispose {
            lifecycle.removeObserver(obs)
            if (YtCommands.webView === webView) YtCommands.webView = null
            webView.stopLoading()
            webView.destroy()
            onPlayingChanged(false)
        }
    }

    AndroidView(
        factory = { webView },
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(Color.Black),
    )
}

/** Anahtar yoksa: kısa açıklama ve anahtar girme alanı. */
@Composable
fun YouTubeKeySetup() {
    val context = LocalContext.current
    val t = LocalRadioTheme.current
    var key by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("YouTube araması için API anahtarı", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        item {
            Text(
                "Google'ın ücretsiz YouTube Data API anahtarını bir kez girmeniz yeterli. " +
                    "Anahtarı console.cloud.google.com adresinden alabilirsiniz (adımlar GitHub sayfasındaki " +
                    "README dosyasında).",
                color = t.onBgDim, fontSize = 13.sp,
            )
        }
        item {
            OutlinedTextField(
                value = key,
                onValueChange = { key = it.trim() },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("AIza…") },
            )
        }
        item {
            Button(
                enabled = key.length > 20,
                onClick = { SettingsStore.update(context) { it.copy(youtubeKey = key) } },
            ) { Text("Kaydet") }
        }
    }
}
