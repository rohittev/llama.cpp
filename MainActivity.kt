package com.example.llama

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.Keep
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.arm.aichat.AiChat
import com.arm.aichat.InferenceEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipInputStream

class MainActivity : AppCompatActivity() {

    private lateinit var web: WebView
    private val prefs by lazy { getSharedPreferences("zz", MODE_PRIVATE) }
    private val engine: InferenceEngine by lazy {
        engineUsed = true
        AiChat.getInferenceEngine(applicationContext)
    }
    private var engineUsed = false
    private var generationJob: Job? = null
    private val loadMutex = Mutex()
    private var chatContext: String = ""
    @Volatile private var loadedModel: String? = null
    @Volatile private var pageReady = false
    private val handler = Handler(Looper.getMainLooper())
    private var watchdog: Runnable? = null
    private var backCount = 0
    private var lastBack = 0L

    private val modelPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    generationJob?.cancel()
                    unloadModel()
                    copyModel(uri)
                    loadAll()
                    pushModels()
                } catch (ex: Exception) {
                    status("error", "Model copy fail: " + (ex.message ?: ex.javaClass.simpleName))
                    pushModels()
                }
            }
        }
    }

    private val treePicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (ex: Exception) {
                // permission may already be held
            }
            prefs.edit().putString(KEY_TREE, uri.toString()).apply()
            lifecycleScope.launch(Dispatchers.IO) { syncAfterTree(uri) }
        }
    }

    private val zipPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            lifecycleScope.launch(Dispatchers.IO) { stageUris(listOf(uri)) }
        }
    }

    private val filesPicker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris != null && uris.isNotEmpty()) {
            lifecycleScope.launch(Dispatchers.IO) { stageUris(uris) }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.setBackgroundColor(0xFF0B0D12.toInt())
        web = WebView(this)
        web.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        web.setBackgroundColor(0xFF0B0D12.toInt())
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = true
        web.webChromeClient = WebChromeClient()
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val u = request?.url?.toString() ?: return true
                val ok = u.startsWith("file://") || u.startsWith("https://zz.local") ||
                    u.startsWith("about:") || u.startsWith("data:")
                return !ok
            }
        }
        web.addJavascriptInterface(ZzBridge(this), "ZZ")
        ViewCompat.setOnApplyWindowInsetsListener(web) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(web)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!File(pkgDir("current"), "index.html").exists()) {
                    finish()
                    return
                }
                val now = System.currentTimeMillis()
                backCount = if (now - lastBack < 2000) backCount + 1 else 1
                lastBack = now
                if (backCount >= 3) {
                    backCount = 0
                    resetBuiltin()
                } else if (backCount == 2) {
                    toast("एक बार और Back दबाओ = Built-in UI पर वापस")
                }
            }
        })
        loadPage()
    }

    override fun onResume() {
        super.onResume()
        if (::web.isInitialized) {
            lifecycleScope.launch(Dispatchers.IO) { pushFolderName() }
        }
    }

    override fun onStop() {
        generationJob?.cancel()
        super.onStop()
    }

    override fun onDestroy() {
        if (engineUsed) {
            try {
                engine.destroy()
            } catch (ex: Exception) {
                // ignore errors while closing
            }
        }
        super.onDestroy()
    }

    // ---------- calls from the web page (through ZzBridge) ----------

    fun onWebReady() {
        pageReady = true
        lifecycleScope.launch(Dispatchers.IO) {
            js("zzMemoryLoaded(" + JSONObject.quote(readText(MEMORY_FILE) ?: "") + ")")
            js("zzChatsLoaded(" + JSONObject.quote(readText(CHATS_FILE) ?: "") + ", false)")
            pushFolderName()
            pushModels()
            js("window.zzPackageInfo && zzPackageInfo(" + packageInfo() + ")")
            val m = prefs.getString(KEY_PKGMSG, null)
            if (m != null) {
                prefs.edit().remove(KEY_PKGMSG).apply()
                toast(m)
                js("window.zzPackageMsg && zzPackageMsg(" + JSONObject.quote(m) + ")")
            }
            ensureLoaded()
        }
    }

    fun send(text: String) {
        generationJob?.cancel()
        generationJob = lifecycleScope.launch(Dispatchers.Default) {
            try {
                engine.sendUserPrompt(text).collect { token ->
                    js("zzToken(" + JSONObject.quote(token) + ")")
                }
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                status("error", "Error: " + (ex.message ?: ex.javaClass.simpleName))
            } finally {
                js("zzDone()")
            }
        }
    }

    fun stop() {
        generationJob?.cancel()
    }

    fun newChat(context: String) {
        generationJob?.cancel()
        chatContext = context
        lifecycleScope.launch(Dispatchers.Default) {
            unloadModel()
            loadAll()
        }
    }

    fun pickModel() {
        runOnUiThread { modelPicker.launch(arrayOf("*/*")) }
    }

    fun selectModel(name: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            val f = File(modelsDir(), File(name).name)
            if (!f.exists()) {
                status("error", "Model file नहीं मिली")
                return@launch
            }
            generationJob?.cancel()
            prefs.edit().putString(KEY_MODEL, f.name).apply()
            unloadModel()
            loadAll()
            pushModels()
        }
    }

    fun deleteModel(name: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            val f = File(modelsDir(), File(name).name)
            val wasActive = f.name == activeModelName()
            if (wasActive) {
                generationJob?.cancel()
                unloadModel()
            }
            f.delete()
            if (wasActive) {
                val next = modelsDir().listFiles()?.firstOrNull { it.isFile && it.name.endsWith(".gguf") }
                if (next != null) {
                    prefs.edit().putString(KEY_MODEL, next.name).apply()
                } else {
                    prefs.edit().remove(KEY_MODEL).apply()
                }
                loadAll()
            }
            pushModels()
        }
    }

    fun pickMemoryFolder() {
        runOnUiThread { treePicker.launch(null) }
    }

    fun saveMemory(text: String) {
        lifecycleScope.launch(Dispatchers.IO) { writeText(MEMORY_FILE, text) }
    }

    fun saveChats(text: String) {
        lifecycleScope.launch(Dispatchers.IO) { writeText(CHATS_FILE, text) }
    }

    // ---------- models ----------

    private fun modelsDir(): File {
        val d = File(filesDir, "models")
        d.mkdirs()
        return d
    }

    private fun activeModelName(): String = prefs.getString(KEY_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL

    private fun modelFile() = File(modelsDir(), activeModelName())

    private fun pushModels() {
        val arr = JSONArray()
        val active = activeModelName()
        val files = modelsDir().listFiles()
        if (files != null) {
            files.filter { it.isFile && it.name.endsWith(".gguf") }
                .sortedBy { it.name }
                .forEach { f ->
                    val o = JSONObject()
                    o.put("name", f.name)
                    o.put("size", f.length())
                    o.put("active", f.name == active)
                    arr.put(o)
                }
        }
        js("zzModels(" + arr.toString() + ")")
    }

    private suspend fun unloadModel() {
        loadedModel = null
        if (!engineUsed) return
        try {
            val e = engine
            e.state.first {
                it is InferenceEngine.State.ModelReady ||
                    it is InferenceEngine.State.Error ||
                    it is InferenceEngine.State.Initialized ||
                    it is InferenceEngine.State.Uninitialized
            }
            val s = e.state.value
            if (s is InferenceEngine.State.ModelReady || s is InferenceEngine.State.Error) {
                e.cleanUp()
            }
        } catch (ex: Exception) {
            // nothing loaded, fine
        }
    }

    private suspend fun ensureLoaded() {
        val name = loadedModel
        if (name != null && name == activeModelName() && modelFile().exists()) {
            status("ready", "ZZ तैयार है (offline): " + name.removeSuffix(".gguf"))
        } else {
            loadAll()
        }
    }

    private suspend fun loadAll() {
        loadMutex.withLock {
            val file = modelFile()
            if (!file.exists()) {
                status("need_model", "पहले model चुनो (Settings में)")
                return
            }
            try {
                status("busy", "Model लोड हो रहा है...")
                val e = engine
                e.state.first { it is InferenceEngine.State.Initialized }
                e.loadModel(file.path)
                e.setSystemPrompt(buildSystemPrompt())
                loadedModel = file.name
                status("ready", "ZZ तैयार है (offline): " + file.name.removeSuffix(".gguf"))
            } catch (ex: Exception) {
                status("error", "Error: " + (ex.message ?: ex.javaClass.simpleName))
            }
        }
    }

    private fun safeModelName(raw: String?): String {
        var n = (raw ?: "model.gguf").replace(Regex("[^A-Za-z0-9._-]"), "_")
        if (n.length > 80) n = n.takeLast(80)
        if (!n.endsWith(".gguf")) n += ".gguf"
        return n
    }

    private fun copyModel(uri: Uri): String {
        val dir = modelsDir()
        val displayName = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
        val name = safeModelName(displayName)
        val total = contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use {
            if (it.moveToFirst()) it.getLong(0) else 0L
        } ?: 0L
        val tmp = File(dir, "zz-model.part")
        try {
            val input = contentResolver.openInputStream(uri) ?: throw IllegalStateException("File khul nahi payi")
            input.use { src ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(1 shl 20)
                    var done = 0L
                    var lastPct = -1
                    while (true) {
                        val n = src.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) {
                            val pct = (done * 100 / total).toInt()
                            if (pct != lastPct) {
                                lastPct = pct
                                status("busy", "Model copy हो रहा है: $pct%")
                            }
                        }
                    }
                }
            }
            val dst = File(dir, name)
            if (dst.exists()) dst.delete()
            if (!tmp.renameTo(dst)) throw IllegalStateException("Model rename fail")
        } catch (ex: Exception) {
            tmp.delete()
            throw ex
        }
        prefs.edit().putString(KEY_MODEL, name).apply()
        return name
    }

    // ---------- memory and chats (phone copy + pendrive copy) ----------

    private fun buildSystemPrompt(): String {
        val sb = StringBuilder(BASE_PROMPT)
        val items = readMemoryItems()
        if (items.isNotEmpty()) {
            sb.append("\n\nयूज़र के बारे में याद रखने वाली बातें:")
            items.forEach { sb.append("\n- ").append(it) }
        }
        if (chatContext.isNotBlank()) {
            sb.append("\n\nयह पुरानी बातचीत है, इसी को आगे बढ़ाओ:\n").append(chatContext)
        }
        return sb.toString()
    }

    private fun readMemoryItems(): List<String> {
        val text = readText(MEMORY_FILE) ?: return emptyList()
        return try {
            val arr = JSONObject(text).getJSONArray("zz_memory")
            List(arr.length()) { arr.getString(it) }
        } catch (ex: Exception) {
            emptyList()
        }
    }

    private fun treeUri(): Uri? = prefs.getString(KEY_TREE, null)?.let { Uri.parse(it) }

    private fun treeReachable(): Boolean {
        val tree = treeUri() ?: return false
        return try {
            val id = DocumentsContract.getTreeDocumentId(tree)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id)
            contentResolver.query(
                children,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                null,
                null,
                null
            )?.use { true } ?: false
        } catch (ex: Exception) {
            false
        }
    }

    private fun readText(name: String): String? {
        val tree = treeUri()
        if (tree != null) {
            try {
                val doc = findDoc(tree, name, false)
                if (doc != null) {
                    val stream = contentResolver.openInputStream(doc)
                    if (stream != null) {
                        return stream.use { it.readBytes().toString(Charsets.UTF_8) }
                    }
                }
            } catch (ex: Exception) {
                // folder not available (pendrive removed): use the phone copy
            }
        }
        val f = File(filesDir, name)
        return if (f.exists()) f.readText() else null
    }

    private fun writeText(name: String, text: String) {
        File(filesDir, name).writeText(text)
        val tree = treeUri() ?: return
        try {
            val doc = findDoc(tree, name, true)
            if (doc != null) {
                contentResolver.openOutputStream(doc, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            }
        } catch (ex: Exception) {
            status(null, "Pendrive me save nahi hui: " + (ex.message ?: ""))
        }
    }

    private fun findDoc(tree: Uri, name: String, create: Boolean): Uri? {
        val treeDocId = DocumentsContract.getTreeDocumentId(tree)
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, treeDocId)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeDocId)
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )
        contentResolver.query(children, cols, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                if (c.getString(1) == name) {
                    return DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0))
                }
            }
        }
        return if (create) {
            DocumentsContract.createDocument(contentResolver, parent, "application/json", name)
        } else {
            null
        }
    }

    private fun defaultFor(name: String): String =
        if (name == MEMORY_FILE) "{\"zz_memory\":[]}" else "{\"chats\":[]}"

    private fun seedUsb(name: String) {
        val local = File(filesDir, name)
        writeText(name, if (local.exists()) local.readText() else defaultFor(name))
    }

    private fun syncAfterTree(tree: Uri) {
        try {
            // memory: the pendrive copy wins if it exists
            val memDoc = findDoc(tree, MEMORY_FILE, false)
            val memText = if (memDoc != null) {
                contentResolver.openInputStream(memDoc)?.use { it.readBytes().toString(Charsets.UTF_8) }
            } else {
                null
            }
            if (memText != null && memText.isNotBlank()) {
                File(filesDir, MEMORY_FILE).writeText(memText)
                js("zzMemoryLoaded(" + JSONObject.quote(memText) + ")")
            } else {
                seedUsb(MEMORY_FILE)
            }

            // chats: the page merges the pendrive chats with the phone chats and saves both
            val chatDoc = findDoc(tree, CHATS_FILE, false)
            val chatText = if (chatDoc != null) {
                contentResolver.openInputStream(chatDoc)?.use { it.readBytes().toString(Charsets.UTF_8) }
            } else {
                null
            }
            if (chatText != null && chatText.isNotBlank()) {
                js("zzChatsLoaded(" + JSONObject.quote(chatText) + ", true)")
            } else {
                seedUsb(CHATS_FILE)
            }
            status(null, "Pendrive folder जुड़ गया")
        } catch (ex: Exception) {
            status(null, "Folder error: " + (ex.message ?: ex.javaClass.simpleName))
        }
        pushFolderName()
    }

    private fun pushFolderName() {
        val tree = treeUri()
        val name = if (tree != null) {
            try {
                Uri.decode(DocumentsContract.getTreeDocumentId(tree))
            } catch (ex: Exception) {
                ""
            }
        } else {
            ""
        }
        val ok = treeReachable()
        js("zzFolder(" + JSONObject.quote(name) + ", " + ok + ")")
    }

    // ---------- package system (self-update) ----------

    private fun pkgDir(n: String) = File(File(filesDir, "pkg").also { it.mkdirs() }, n)

    private fun loadPage() {
        pageReady = false
        val idx = File(pkgDir("current"), "index.html")
        if (idx.exists()) {
            web.loadUrl("file://" + idx.absolutePath)
            armWatchdog()
        } else {
            web.loadDataWithBaseURL("https://zz.local/", ZzHtml.PAGE, "text/html", "utf-8", null)
        }
    }

    private fun armWatchdog() {
        watchdog?.let { handler.removeCallbacks(it) }
        val r = Runnable { if (!pageReady) rollbackPackage(true) }
        watchdog = r
        handler.postDelayed(r, 10000)
    }

    private fun toast(t: String) {
        runOnUiThread { Toast.makeText(this, t, Toast.LENGTH_LONG).show() }
    }

    private fun readMeta(dir: File): JSONObject {
        return try {
            JSONObject(File(dir, "zz.json").readText())
        } catch (ex: Exception) {
            JSONObject()
        }
    }

    private fun displayName(uri: Uri): String {
        return contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: "file"
    }

    fun packageInfo(): String {
        val o = JSONObject()
        val cur = pkgDir("current")
        val active = File(cur, "index.html").exists()
        val m = if (active) readMeta(cur) else JSONObject()
        o.put("active", active)
        o.put("name", m.optString("name", ""))
        o.put("version", m.optString("version", ""))
        o.put("hasPrevious", File(pkgDir("previous"), "index.html").exists())
        return o.toString()
    }

    fun pickPackageZip() {
        runOnUiThread { zipPicker.launch(arrayOf("*/*")) }
    }

    fun pickPackageFiles() {
        runOnUiThread { filesPicker.launch(arrayOf("*/*")) }
    }

    fun applyCode(code: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                if (code.isBlank()) throw IllegalStateException("Code खाली है")
                val staging = pkgDir("staging")
                staging.deleteRecursively()
                staging.mkdirs()
                File(staging, "index.html").writeText(code)
                val meta = JSONObject()
                meta.put("name", "pasted-code")
                meta.put("version", System.currentTimeMillis().toString())
                meta.put("type", "full")
                File(staging, "zz.json").writeText(meta.toString())
                finishStage()
            } catch (ex: Exception) {
                stageFailed(ex)
            }
        }
    }

    private fun stageFailed(ex: Exception) {
        pkgDir("staging").deleteRecursively()
        pkgDir("new").deleteRecursively()
        val msg = "Package नहीं लगा: " + (ex.message ?: ex.javaClass.simpleName)
        toast(msg)
        js("window.zzPackageError && zzPackageError(" + JSONObject.quote(msg) + ")")
    }

    private fun stageUris(uris: List<Uri>) {
        try {
            val staging = pkgDir("staging")
            pkgDir("new").deleteRecursively()
            staging.deleteRecursively()
            staging.mkdirs()
            if (uris.size == 1 && displayName(uris[0]).lowercase().endsWith(".zip")) {
                extractZip(uris[0], staging)
            } else {
                if (uris.size > 50) throw IllegalStateException("बहुत ज़्यादा files (50 तक)")
                for (u in uris) {
                    var n = displayName(u).replace(Regex("[^A-Za-z0-9._-]"), "_")
                    if (n.isEmpty() || n.startsWith(".")) n = "file_" + System.nanoTime()
                    val input = contentResolver.openInputStream(u) ?: throw IllegalStateException("File खुली नहीं")
                    input.use { s -> File(staging, n).outputStream().use { o -> s.copyTo(o) } }
                }
                val htmls = staging.listFiles()?.filter { it.isFile && it.name.endsWith(".html") } ?: emptyList()
                if (htmls.size == 1 && !File(staging, "index.html").exists() && !File(staging, "zz.json").exists()) {
                    htmls[0].renameTo(File(staging, "index.html"))
                }
            }
            finishStage()
        } catch (ex: Exception) {
            stageFailed(ex)
        }
    }

    private fun extractZip(uri: Uri, dest: File) {
        val base = dest.canonicalPath
        var count = 0
        var total = 0L
        val input = contentResolver.openInputStream(uri) ?: throw IllegalStateException("Zip खुली नहीं")
        ZipInputStream(input.buffered()).use { zis ->
            val buf = ByteArray(1 shl 16)
            while (true) {
                val e = zis.nextEntry ?: break
                if (e.name.startsWith("__MACOSX")) continue
                val out = File(dest, e.name)
                if (!out.canonicalPath.startsWith(base + File.separator)) {
                    throw IllegalStateException("Zip में गलत path है")
                }
                if (e.isDirectory) {
                    out.mkdirs()
                    continue
                }
                count++
                if (count > 500) throw IllegalStateException("Zip में बहुत ज़्यादा files (500 तक)")
                out.parentFile?.mkdirs()
                out.outputStream().use { o ->
                    while (true) {
                        val n = zis.read(buf)
                        if (n < 0) break
                        o.write(buf, 0, n)
                        total += n
                        if (total > 200L * 1024 * 1024) throw IllegalStateException("Zip बहुत बड़ी है (200MB तक)")
                    }
                }
            }
        }
        // a single top-level folder: move its content up
        val kids = dest.listFiles() ?: return
        if (kids.size == 1 && kids[0].isDirectory) {
            val inner = kids[0]
            val tmp = File(dest.parentFile, "staging_tmp")
            tmp.deleteRecursively()
            if (inner.renameTo(tmp)) {
                dest.deleteRecursively()
                tmp.renameTo(dest)
            }
        }
    }

    private fun finishStage() {
        val staging = pkgDir("staging")
        val nw = pkgDir("new")
        val cur = pkgDir("current")
        val meta = readMeta(staging)
        val hasIndex = File(staging, "index.html").exists()
        val type = if (meta.optString("type", if (hasIndex) "full" else "patch") == "patch") "patch" else "full"
        nw.deleteRecursively()
        if (type == "patch") {
            if (!File(cur, "index.html").exists()) {
                throw IllegalStateException("Patch के लिए पहले एक full package चाहिए")
            }
            cur.copyRecursively(nw, true)
        } else {
            nw.mkdirs()
        }
        staging.copyRecursively(nw, true)
        val idx = File(nw, "index.html")
        if (!idx.exists()) throw IllegalStateException("index.html नहीं मिली")
        if (!idx.readText().contains("ZZ.start")) {
            throw IllegalStateException("index.html में ZZ.start() नहीं है")
        }
        val files = nw.walkTopDown().filter { it.isFile }.toList()
        val size = files.sumOf { it.length() }
        val m = readMeta(nw)
        val msg = "नाम: " + m.optString("name", "(बिना नाम)") +
            "\nversion: " + m.optString("version", "-") +
            "\ntype: " + type +
            "\nfiles: " + files.size + ", size: " + (size / 1024) + " KB" +
            "\n\nध्यान: यह package तुम्हारी chats, memory और model तक पहुँच सकता है। सिर्फ़ भरोसे का code लगाओ। " +
            "नया UI 10 सेकंड में न खुले तो पिछला version अपने-आप लौट आएगा।"
        runOnUiThread {
            AlertDialog.Builder(this)
                .setTitle("ZZ update लगाऊँ?")
                .setMessage(msg)
                .setCancelable(false)
                .setPositiveButton("लगाओ") { _, _ ->
                    lifecycleScope.launch(Dispatchers.IO) { applyNew(m.optString("name", "")) }
                }
                .setNegativeButton("रद्द") { _, _ ->
                    lifecycleScope.launch(Dispatchers.IO) {
                        pkgDir("staging").deleteRecursively()
                        pkgDir("new").deleteRecursively()
                    }
                }
                .show()
        }
    }

    private fun applyNew(name: String) {
        val cur = pkgDir("current")
        val prev = pkgDir("previous")
        val nw = pkgDir("new")
        if (!File(nw, "index.html").exists()) {
            toast("Update तैयार नहीं मिला")
            return
        }
        prev.deleteRecursively()
        if (cur.exists()) cur.renameTo(prev)
        if (!nw.renameTo(cur)) {
            prev.renameTo(cur)
            toast("Update नहीं लग पाया")
            return
        }
        pkgDir("staging").deleteRecursively()
        prefs.edit().putString(KEY_PKGMSG, "Update लग गया: " + name).apply()
        runOnUiThread { loadPage() }
    }

    fun rollbackPackage(auto: Boolean) {
        val cur = pkgDir("current")
        val prev = pkgDir("previous")
        cur.deleteRecursively()
        val msg = if (prev.exists() && prev.renameTo(cur)) "पिछला version वापस आ गया" else "Built-in UI पर लौट आए"
        val pre = if (auto) "नया UI 10 सेकंड में नहीं खुला, इसलिए " else ""
        prefs.edit().putString(KEY_PKGMSG, pre + msg).apply()
        runOnUiThread { loadPage() }
    }

    fun resetBuiltin() {
        pkgDir("current").deleteRecursively()
        prefs.edit().putString(KEY_PKGMSG, "Built-in UI पर लौट आए").apply()
        runOnUiThread { loadPage() }
    }

    // data files for packages (phone copy + pendrive copy)
    private fun dataName(name: String): String? {
        if (!Regex("[A-Za-z0-9._-]{1,60}").matches(name)) return null
        return "data_" + name
    }

    fun readData(name: String): String {
        val n = dataName(name) ?: return ""
        return readText(n) ?: ""
    }

    fun writeData(name: String, text: String) {
        val n = dataName(name) ?: return
        lifecycleScope.launch(Dispatchers.IO) { writeText(n, text) }
    }

    // ---------- helpers ----------

    private fun js(code: String) {
        runOnUiThread { web.evaluateJavascript(code, null) }
    }

    private fun status(state: String?, text: String) {
        val o = JSONObject()
        if (state != null) o.put("state", state)
        o.put("text", text)
        js("zzStatus(" + o.toString() + ")")
    }

    companion object {
        private const val DEFAULT_MODEL = "zz-model.gguf"
        private const val MEMORY_FILE = "zz_memory.json"
        private const val CHATS_FILE = "zz_chats.json"
        private const val KEY_TREE = "memory_tree"
        private const val KEY_MODEL = "active_model"
        private const val KEY_PKGMSG = "pkg_msg"
        private const val BASE_PROMPT =
            "तुम ZZ हो, Zhavor का निजी offline AI सहायक। हमेशा सरल हिंदी (देवनागरी) में जवाब दो, " +
                "ज़रूरत हो तो आसान English शब्द मिला सकते हो। जवाब छोटे, सीधे और साफ रखो। " +
                "किसी बात का पक्का पता न हो तो साफ कह दो कि पता नहीं।"
    }
}

@Keep
class ZzBridge(private val host: MainActivity) {
    @Keep
    @JavascriptInterface
    fun start() = host.onWebReady()

    @Keep
    @JavascriptInterface
    fun send(text: String) = host.send(text)

    @Keep
    @JavascriptInterface
    fun stop() = host.stop()

    @Keep
    @JavascriptInterface
    fun newChat(context: String) = host.newChat(context)

    @Keep
    @JavascriptInterface
    fun pickModel() = host.pickModel()

    @Keep
    @JavascriptInterface
    fun selectModel(name: String) = host.selectModel(name)

    @Keep
    @JavascriptInterface
    fun deleteModel(name: String) = host.deleteModel(name)

    @Keep
    @JavascriptInterface
    fun pickMemoryFolder() = host.pickMemoryFolder()

    @Keep
    @JavascriptInterface
    fun saveMemory(text: String) = host.saveMemory(text)

    @Keep
    @JavascriptInterface
    fun saveChats(text: String) = host.saveChats(text)

    @Keep
    @JavascriptInterface
    fun readData(name: String): String = host.readData(name)

    @Keep
    @JavascriptInterface
    fun writeData(name: String, text: String) = host.writeData(name, text)

    @Keep
    @JavascriptInterface
    fun info(): String = host.packageInfo()

    @Keep
    @JavascriptInterface
    fun pickPackageZip() = host.pickPackageZip()

    @Keep
    @JavascriptInterface
    fun pickPackageFiles() = host.pickPackageFiles()

    @Keep
    @JavascriptInterface
    fun applyCode(code: String) = host.applyCode(code)

    @Keep
    @JavascriptInterface
    fun rollbackPackage() = host.rollbackPackage(false)

    @Keep
    @JavascriptInterface
    fun resetBuiltin() = host.resetBuiltin()
}
