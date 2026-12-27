package com.arabaradyosu.ui

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.arabaradyosu.alarm.AlarmSettings
import com.arabaradyosu.alarm.RadioAlarm
import com.arabaradyosu.data.Prefs
import com.arabaradyosu.data.SettingsStore
import com.arabaradyosu.data.Station
import com.arabaradyosu.data.StationRepository
import com.arabaradyosu.player.RadioService
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Tab { FAVORITES, ALL, YOUTUBE, SETTINGS }

data class UiState(
    val stations: List<Station> = emptyList(),
    val favorites: List<Station> = emptyList(),
    val loading: Boolean = false,
    val listError: String? = null,
    val query: String = "",
    val tab: Tab = Tab.FAVORITES,
    val current: Station? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val playError: Boolean = false,
    val nowPlaying: String? = null,
    val sleepEnd: Long = 0L,
    val alarm: AlarmSettings = AlarmSettings(),
) {
    val visibleStations: List<Station>
        get() {
            val base = when (tab) {
                Tab.FAVORITES -> favorites
                Tab.ALL -> stations
                Tab.SETTINGS, Tab.YOUTUBE -> return emptyList()
            }
            val q = query.trim().lowercase()
            if (q.isEmpty()) return base
            return base.filter { it.name.lowercase().contains(q) || it.tags.lowercase().contains(q) }
        }

    fun isFavorite(s: Station) = favorites.any { it.id == s.id }

    /** Yayındaki "Sanatçı - Şarkı" bilgisinden şarkı adı ve sanatçı. */
    private val songParts: Pair<String?, String?>
        get() {
            val np = nowPlaying?.trim().orEmpty()
            if (np.isEmpty()) return null to null
            val i = np.indexOf(" - ")
            return if (i > 0) np.substring(i + 3).trim() to np.substring(0, i).trim() else np to null
        }
    val songTitle: String? get() = songParts.first?.ifBlank { null }
    val songArtist: String? get() = songParts.second?.ifBlank { null }
}

class MainViewModel(private val app: Application) : AndroidViewModel(app) {

    private val repo = StationRepository(app)

    private val _ui = MutableStateFlow(
        UiState(
            stations = repo.cachedStations(),
            favorites = repo.favorites(),
            current = repo.lastStation(),
            sleepEnd = Prefs.sleepEnd(app),
            alarm = RadioAlarm.settings(app),
        ).let { if (it.favorites.isEmpty()) it.copy(tab = Tab.ALL) else it }
    )
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = syncFromPlayer(player)
    }

    init {
        connect()
        refresh()
    }

    private fun connect() {
        val token = SessionToken(app, ComponentName(app, RadioService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching { future.get() }.onSuccess { c ->
                controller = c
                c.addListener(listener)
                syncFromPlayer(c)
                autoPlayIfWanted(c)
            }
        }, ContextCompat.getMainExecutor(app))
    }

    /** Uygulama açılır açılmaz son istasyonu çal (Ayarlar › Açılışta çal). */
    private fun autoPlayIfWanted(c: MediaController) {
        if (!SettingsStore.current(app).autoPlayOnOpen) return
        if (c.isPlaying || c.playWhenReady) return
        val st = _ui.value.current ?: _ui.value.favorites.firstOrNull() ?: return
        play(st)
    }

    private fun syncFromPlayer(p: Player) {
        val item = p.currentMediaItem
        val station = item?.mediaId?.let { id ->
            _ui.value.favorites.firstOrNull { it.id == id }
                ?: _ui.value.stations.firstOrNull { it.id == id }
                ?: _ui.value.current?.takeIf { it.id == id }
        } ?: _ui.value.current
        val title = p.mediaMetadata.title?.toString()
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals(station?.name, ignoreCase = true) }
        _ui.update {
            it.copy(
                current = station,
                isPlaying = p.isPlaying,
                isBuffering = p.playWhenReady && p.playbackState == Player.STATE_BUFFERING,
                playError = p.playerError != null,
                nowPlaying = if (p.isPlaying) title else null,
                sleepEnd = Prefs.sleepEnd(app),
            )
        }
    }

    fun refresh() {
        if (_ui.value.loading) return
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, listError = null) }
            try {
                val list = repo.fetchTurkishStations()
                _ui.update { it.copy(stations = list, loading = false) }
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        loading = false,
                        listError = if (it.stations.isEmpty())
                            "İstasyon listesi alınamadı. İnternet bağlantınızı kontrol edin." else null,
                    )
                }
            }
        }
    }

    fun setQuery(q: String) = _ui.update { it.copy(query = q) }

    fun setTab(t: Tab) = _ui.update { it.copy(tab = t, query = "") }

    fun play(station: Station) {
        repo.saveLast(station)
        _ui.update { it.copy(current = station, playError = false, nowPlaying = null) }
        controller?.run {
            setMediaItem(RadioService.mediaItemFor(station))
            prepare()
            play()
        }
    }

    /** YouTube çalmaya başlayınca radyoyu sustur. */
    fun stopRadio() {
        controller?.let { if (it.isPlaying || it.playWhenReady) it.stop() }
    }

    fun togglePlay() {
        val c = controller ?: return
        if (c.isPlaying || c.playWhenReady) {
            c.stop()
        } else {
            _ui.value.current?.let { play(it) }
        }
    }

    /** Önceki/sonraki istasyon: favoriler varsa onlar arasında, yoksa listede gezinir. */
    fun skip(delta: Int) {
        controller?.let { c ->
            if (delta > 0) c.seekToNext() else c.seekToPrevious()
            return
        }
        val s = _ui.value
        val list = s.favorites.ifEmpty { s.visibleStations }
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == s.current?.id }
        val next = if (idx < 0) list.first() else list[((idx + delta) % list.size + list.size) % list.size]
        play(next)
    }

    fun toggleFavorite(station: Station) {
        val favs = _ui.value.favorites
        val updated = if (favs.any { it.id == station.id }) favs.filterNot { it.id == station.id } else favs + station
        repo.saveFavorites(updated)
        _ui.update { it.copy(favorites = updated) }
    }

    fun setSleepTimer(minutes: Int) {
        runCatching {
            app.startService(
                Intent(app, RadioService::class.java)
                    .setAction(RadioService.ACTION_SLEEP)
                    .putExtra(RadioService.EXTRA_MINUTES, minutes)
            )
        }
        val end = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
        _ui.update { it.copy(sleepEnd = end) }
    }

    fun refreshSleep() = _ui.update { it.copy(sleepEnd = Prefs.sleepEnd(app)) }

    fun saveAlarm(settings: AlarmSettings) {
        RadioAlarm.save(app, settings)
        RadioAlarm.schedule(app)
        _ui.update { it.copy(alarm = settings) }
    }

    override fun onCleared() {
        controller?.removeListener(listener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
