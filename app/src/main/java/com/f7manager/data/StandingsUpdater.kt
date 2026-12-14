package com.f7manager.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URL
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import kotlin.coroutines.resume

/** Desde dónde se ha actualizado la clasificación. */
enum class StandingsSource(val label: String) { WEB("web"), GITHUB("GitHub") }

/**
 * Actualiza la clasificación: primero leyendo la página pública en un WebView invisible
 * (como un navegador normal) y, si falla, descargando el JSON que deja la tarea programada en GitHub.
 */
object StandingsUpdater {
    const val PAGE_URL = "https://ligasfutbolsiete.com/liga-diario-2026-2027/clasificacion"
    const val GITHUB_URL = "https://raw.githubusercontent.com/fedomi/F7Manager/main/data/clasificacion.json"
    private val MADRID: ZoneId = ZoneId.of("Europe/Madrid")
    private const val DESKTOP_UA =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36"

    /** Comprueba que los números de cada fila cuadran. */
    fun validate(s: Standings) {
        require(s.groups.isNotEmpty()) { "Sin grupos" }
        s.groups.forEach { g ->
            require(g.rows.isNotEmpty()) { "${g.name}: sin equipos" }
            g.rows.forEach { r ->
                require(r.team.isNotBlank()) { "Equipo sin nombre" }
                require(r.points == 3 * r.won + r.drawn) { "${r.team}: puntos" }
                require(r.played == r.won + r.drawn + r.lost) { "${r.team}: jugados" }
                require(r.goalDifference == r.goalsFor - r.goalsAgainst) { "${r.team}: diferencia de goles" }
            }
        }
    }

    /** Descarga el JSON publicado en GitHub. Devuelve el texto validado o null. */
    suspend fun fromGitHub(): String? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = URL(GITHUB_URL).openConnection() as HttpURLConnection
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("Cache-Control", "no-cache")
            try {
                check(conn.responseCode == 200) { "HTTP ${conn.responseCode}" }
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                validate(StandingsStore.parse(text))
                text
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    /**
     * Lee la página pública en un WebView fuera de pantalla con el mismo script que usa la tarea
     * programada (assets/extract_standings.js). Devuelve el JSON completo validado o null.
     */
    suspend fun fromWeb(context: Context, current: Standings?): String? {
        val script = withContext(Dispatchers.IO) {
            context.assets.open("extract_standings.js").bufferedReader().use { it.readText() }
        }
        val raw = withContext(Dispatchers.Main) { withTimeoutOrNull(30_000) { runInWebView(context, script) } }
            ?: return null
        return runCatching {
            val result = JSONObject(raw)
            check(result.optBoolean("ok")) { result.optString("error") }
            val data = result.getJSONObject("data")
            val json = JSONObject()
                .put("liga", current?.league?.ifBlank { null } ?: "Liga Diario 2026-2027")
                .put("torneo", data.optString("torneo").ifBlank { current?.tournament ?: "" })
                .put("fuente", PAGE_URL)
                .put("fecha_consulta", LocalDate.now(MADRID).toString())
                .put("leyenda_resultados", JSONObject().put("V", "victoria").put("E", "empate").put("D", "derrota"))
                .put("grupos", data.getJSONArray("grupos") as JSONArray)
            val text = json.toString(2)
            validate(StandingsStore.parse(text))
            text
        }.getOrNull()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun runInWebView(context: Context, script: String): String? =
        suspendCancellableCoroutine { cont ->
            val handler = Handler(Looper.getMainLooper())
            val webView = WebView(context)
            var finished = false
            fun finish(value: String?) {
                if (finished) return
                finished = true
                handler.removeCallbacksAndMessages(null)
                webView.stopLoading()
                webView.destroy()
                if (cont.isActive) cont.resume(value)
            }
            cont.invokeOnCancellation { handler.post { finish(null) } }

            webView.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                userAgentString = DESKTOP_UA
                useWideViewPort = true
                loadWithOverviewMode = true
            }
            // Tamaño de escritorio para que la página monte todas las columnas.
            webView.layout(0, 0, 1280, 900)

            val wrapped = "(function(){try{return JSON.stringify({ok:true,data:(\n$script\n)});}" +
                "catch(e){return JSON.stringify({ok:false,error:String(e)});}})()"
            var tries = 0
            lateinit var poll: Runnable
            poll = Runnable {
                webView.evaluateJavascript("document.querySelectorAll('table tbody tr').length") { count ->
                    if ((count?.toIntOrNull() ?: 0) > 0) {
                        // Hay filas: espera un poco a que se pinten todas las tablas y extrae.
                        handler.postDelayed({
                            webView.evaluateJavascript(wrapped) { value ->
                                finish(runCatching { JSONTokener(value).nextValue() as? String }.getOrNull())
                            }
                        }, 1_500)
                    } else if (++tries < 40) {
                        handler.postDelayed(poll, 700)
                    } else {
                        finish(null)
                    }
                }
            }
            webView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    if (tries == 0) handler.postDelayed(poll, 1_000)
                }
            }
            webView.loadUrl(PAGE_URL)
        }

    /** true si los datos son anteriores al último martes a las 13:00 (hora de Madrid). */
    fun isStale(updated: String?): Boolean {
        val date = runCatching { LocalDate.parse(updated?.take(10)) }.getOrNull() ?: return true
        val now = ZonedDateTime.now(MADRID)
        var lastUpdate = now.with(TemporalAdjusters.previousOrSame(DayOfWeek.TUESDAY)).with(LocalTime.of(13, 0))
        if (lastUpdate.isAfter(now)) lastUpdate = lastUpdate.minusWeeks(1)
        return date.atTime(LocalTime.of(13, 0)).atZone(MADRID).isBefore(lastUpdate)
    }
}
