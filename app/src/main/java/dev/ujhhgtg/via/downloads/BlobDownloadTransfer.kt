package dev.ujhhgtg.via.downloads

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Base64
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.engine.EnginePage
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject

/**
 * Chunked 64KiB streaming `blob:` download bridge modeled after Via 7.7.0 (`hd.java` / `ed.java`).
 * Streams Blob slices directly into a temp cache file on a serial I/O executor, avoiding large
 * in-memory Data URL strings and OOM failures, then hands the completed file to [DownloadStreamRegistry].
 */
internal class BlobDownloadTransfer(
    private val context: Context,
    private val onComplete: (request: DownloadRequest, streamId: String, size: Long, mimeType: String?) -> Unit,
    private val onFailure: (errorCode: Int, message: String) -> Unit,
) {
    private class Session(
        val id: String,
        val pageId: Int,
        val request: DownloadRequest,
        val file: File,
        var output: FileOutputStream?,
        var expectedSize: Long = -1L,
        var mimeType: String? = null,
        var writtenBytes: Long = 0L,
        var started: Boolean = false,
        @Volatile var finished: Boolean = false,
        var timeoutTask: Runnable? = null,
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val sessions = ConcurrentHashMap<String, Session>()

    fun start(page: EnginePage, secret: String, request: DownloadRequest): Boolean {
        val file = runCatching {
            File.createTempFile("via-download-blob-", ".part", context.cacheDir)
        }.getOrNull()
        if (file == null) {
            dispatchFailure(ERR_CACHE)
            return false
        }
        val output = runCatching { FileOutputStream(file) }.getOrNull()
        if (output == null) {
            file.delete()
            dispatchFailure(ERR_CACHE)
            return false
        }
        val id = UUID.randomUUID().toString()
        val session = Session(id = id, pageId = page.id, request = request, file = file, output = output)
        sessions[id] = session
        scheduleTimeout(session)
        page.evaluate(buildTransferScript(secret, request.url, id))
        return true
    }

    fun handleMessage(message: JSONObject): Boolean {
        if (message.optString("action") != ACTION_BLOB_DOWNLOAD) return false
        val id = message.optString("id")
        val event = message.optString("event")
        if (id.isEmpty() || event.isEmpty()) return true
        io.execute { processEvent(id, event, message) }
        return true
    }

    fun cancelForPage(pageId: Int) {
        io.execute {
            val targets = sessions.values.filter { it.pageId == pageId }
            targets.forEach { abortSession(it, ERR_INTERRUPTED, notify = false) }
        }
    }

    fun dispose() {
        io.execute {
            sessions.values.toList().forEach { abortSession(it, ERR_INTERRUPTED, notify = false) }
        }
        io.shutdown()
    }

    private fun processEvent(id: String, event: String, message: JSONObject) {
        val session = sessions[id] ?: return
        if (session.finished) return
        when (event) {
            "begin" -> {
                if (session.started) {
                    abortSession(session, ERR_INVALID_DATA, notify = true)
                    return
                }
                val size = message.optLong("size", -1L)
                if (size < 0L) {
                    abortSession(session, ERR_INVALID_DATA, notify = true)
                    return
                }
                session.started = true
                session.expectedSize = size
                session.mimeType = message.optString("mimeType").takeIf(String::isNotBlank)
                scheduleTimeout(session)
            }
            "chunk" -> {
                if (!session.started) {
                    abortSession(session, ERR_INVALID_DATA, notify = true)
                    return
                }
                val offset = message.optLong("offset", -1L)
                if (offset != session.writtenBytes) {
                    abortSession(session, ERR_INVALID_DATA, notify = true)
                    return
                }
                val base64 = message.optString("data")
                val bytes = runCatching { Base64.decode(base64, Base64.DEFAULT) }.getOrNull()
                if (bytes == null) {
                    abortSession(session, ERR_INVALID_DATA, notify = true)
                    return
                }
                try {
                    val out = session.output ?: throw IllegalStateException("closed")
                    if (bytes.isNotEmpty()) {
                        out.write(bytes)
                        session.writtenBytes += bytes.size
                    }
                    scheduleTimeout(session)
                } catch (_: Exception) {
                    abortSession(session, ERR_CACHE, notify = true)
                }
            }
            "finish" -> {
                if (!session.started || (session.expectedSize >= 0 && session.writtenBytes != session.expectedSize)) {
                    abortSession(session, ERR_INVALID_DATA, notify = true)
                    return
                }
                session.finished = true
                cancelTimeout(session)
                sessions.remove(session.id)
                try {
                    session.output?.apply { flush(); close() }
                    session.output = null
                } catch (_: Exception) {
                    session.file.delete()
                    dispatchFailure(ERR_CACHE)
                    return
                }
                val streamId = DownloadStreamRegistry.registerFile(session.file)
                val size = session.writtenBytes
                val mime = session.mimeType ?: session.request.mimeType
                val req = session.request
                mainHandler.post { onComplete(req, streamId, size, mime) }
            }
            "abort" -> {
                val code = message.optInt("errorCode", ERR_FAILED)
                abortSession(session, if (code > 0) code else ERR_FAILED, notify = code != -1)
            }
        }
    }

    private fun scheduleTimeout(session: Session) {
        cancelTimeout(session)
        val task = Runnable {
            io.execute {
                if (!session.finished && sessions[session.id] === session) {
                    abortSession(session, ERR_TIMEOUT, notify = true)
                }
            }
        }
        session.timeoutTask = task
        mainHandler.postDelayed(task, TRANSFER_TIMEOUT_MS)
    }

    private fun cancelTimeout(session: Session) {
        session.timeoutTask?.let(mainHandler::removeCallbacks)
        session.timeoutTask = null
    }

    private fun abortSession(session: Session, errorCode: Int, notify: Boolean) {
        if (session.finished) return
        session.finished = true
        cancelTimeout(session)
        sessions.remove(session.id)
        runCatching { session.output?.close() }
        session.output = null
        session.file.delete()
        if (notify) dispatchFailure(errorCode)
    }

    private fun dispatchFailure(errorCode: Int) {
        val baseRes = when (errorCode) {
            ERR_SOURCE -> R.string.blob_error_source
            ERR_FETCH -> R.string.blob_error_fetch
            ERR_READ -> R.string.blob_error_read
            ERR_TIMEOUT -> R.string.blob_error_timeout
            ERR_INTERRUPTED -> R.string.blob_error_interrupted
            ERR_CACHE -> R.string.blob_error_cache
            ERR_INVALID_DATA -> R.string.blob_error_invalid_data
            else -> R.string.blob_download_failed
        }
        val text = context.getString(R.string.blob_error_with_code, context.getString(baseRes), errorCode)
        mainHandler.post { onFailure(errorCode, text) }
    }

    companion object {
        const val ACTION_BLOB_DOWNLOAD = "blobDownload"
        private const val CHUNK_SIZE = 65_536
        private const val TRANSFER_TIMEOUT_MS = 30_000L

        const val ERR_SOURCE = 1
        const val ERR_FETCH = 2
        const val ERR_READ = 3
        const val ERR_TIMEOUT = 4
        const val ERR_INTERRUPTED = 5
        const val ERR_CACHE = 6
        const val ERR_INVALID_DATA = 7
        const val ERR_FAILED = 8

        internal fun buildTransferScript(secret: String, blobUrl: String, transferId: String): String {
            fun jsQuote(value: String) = dev.ujhhgtg.via.browser.DocumentScripts.jsString(value)
            val args = "[${jsQuote(secret)},${jsQuote(blobUrl)},${jsQuote(transferId)}]"
            return "javascript:(function(args){" +
                "var secret=args[0],url=args[1],id=args[2],done=false,reader=null,xhr=null,offset=0,chunkSize=$CHUNK_SIZE;" +
                "function send(ev,payload){payload=payload||{};payload.action='$ACTION_BLOB_DOWNLOAD';payload.id=id;payload.event=ev;try{window.via.postMessage(secret,JSON.stringify(payload));return true;}catch(e){return false;}}" +
                "function cleanup(){done=true;window.removeEventListener('pagehide',onHide);}" +
                "function fail(code){if(done)return;cleanup();try{if(reader&&reader.readyState===1)reader.abort();}catch(e){}try{if(xhr)xhr.abort();}catch(e){}send('abort',{errorCode:code});}" +
                "function onHide(){fail($ERR_INTERRUPTED);}" +
                "function transfer(blob){if(done)return;try{" +
                "if(!send('begin',{size:blob.size,mimeType:blob.type||''})){fail($ERR_SOURCE);return;}" +
                "reader=new FileReader();" +
                "reader.onerror=reader.onabort=function(){fail($ERR_READ);};" +
                "reader.onload=function(){if(done)return;try{" +
                "var res=reader.result||'';var comma=res.indexOf(',');var b64=comma>=0?res.substring(comma+1):'';" +
                "if(!send('chunk',{offset:offset,data:b64})){fail($ERR_SOURCE);return;}" +
                "offset=Math.min(blob.size,offset+chunkSize);next();" +
                "}catch(e){fail($ERR_READ);}};" +
                "function next(){if(done)return;if(offset>=blob.size){if(send('finish'))cleanup();else fail($ERR_SOURCE);return;}reader.readAsDataURL(blob.slice(offset,Math.min(blob.size,offset+chunkSize)));}" +
                "next();" +
                "}catch(e){fail($ERR_READ);}}" +
                "window.addEventListener('pagehide',onHide);" +
                "try{var cache=window['via-blob-test'];if(cache&&cache[url]){transfer(cache[url]);}else{" +
                "xhr=new XMLHttpRequest();xhr.open('GET',url,true);xhr.responseType='blob';xhr.timeout=$TRANSFER_TIMEOUT_MS;" +
                "xhr.onload=function(){if(xhr.status===200&&xhr.response)transfer(xhr.response);else fail($ERR_FETCH);};" +
                "xhr.onerror=xhr.onabort=function(){fail($ERR_FETCH);};" +
                "xhr.ontimeout=function(){fail($ERR_TIMEOUT);};" +
                "xhr.send();" +
                "}}catch(e){fail($ERR_FETCH);}" +
                "})($args);"
        }
    }
}
