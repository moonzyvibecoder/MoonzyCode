package com.moonzydev.moonzycode

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var githubAuth: GitHubAuthManager
    private lateinit var githubApi: GitHubApiClient
    private val executor = Executors.newCachedThreadPool()
    private var currentUri: Uri? = null
    private var pendingSave = ""
    private var pendingSaveName = "untitled.txt"
    private var githubFileSha: String? = null
    private var githubFileOwner = ""
    private var githubFileRepo = ""
    private var githubFilePath = ""
    private var githubFileBranch = ""
    private val openRequest = 100
    private val saveRequest = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        githubAuth = GitHubAuthManager(this)
        githubApi = GitHubApiClient(BuildConfig.GITHUB_CLIENT_ID)
        window.statusBarColor = android.graphics.Color.rgb(9, 13, 22)
        window.navigationBarColor = android.graphics.Color.rgb(17, 24, 39)
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        web = WebView(this).apply {
            setBackgroundColor(android.graphics.Color.rgb(9, 13, 22))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.allowContentAccess = false
            settings.allowFileAccessFromFileURLs = false
            settings.allowUniversalAccessFromFileURLs = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.safeBrowsingEnabled = true
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url ?: return true
                    return !(url.scheme == "file" && url.path?.startsWith("/android_asset/") == true)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    injectGitHubPanel()
                }
            }
            addJavascriptInterface(EditorBridge(), "Android")
            loadUrl("file:///android_asset/editor.html")
        }
        setContentView(web)
    }

    private inner class EditorBridge {
        @JavascriptInterface fun openFile() { runOnUiThread { launchOpen() } }
        @JavascriptInterface fun save(content: String, name: String) { runOnUiThread { saveContent(content, name) } }
        @JavascriptInterface fun saveAs(content: String, name: String) {
            runOnUiThread { pendingSave = content; pendingSaveName = name; launchSaveAs() }
        }
        @JavascriptInterface fun terminal(command: String) { runOnUiThread { runSafeCommand(command) } }

        @JavascriptInterface fun openExternal(url: String) {
            runOnUiThread {
                try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                catch (e: Exception) { toast("Tidak bisa membuka browser: ${e.message}") }
            }
        }

        @JavascriptInterface fun beginGitHubLogin() {
            executor.execute {
                try {
                    val device = githubApi.requestDeviceCode()
                    val payload = JSONObject()
                        .put("userCode", device.userCode)
                        .put("verificationUri", device.verificationUri)
                        .put("expiresIn", device.expiresIn)
                    callJs("onDeviceCode", payload)
                    var interval = device.interval.coerceAtLeast(5)
                    val deadline = System.currentTimeMillis() + device.expiresIn * 1000L
                    while (System.currentTimeMillis() < deadline) {
                        Thread.sleep(interval * 1000L)
                        val response = githubApi.pollDeviceToken(device.deviceCode)
                        val error = response.optString("error")
                        when (error) {
                            "authorization_pending" -> callJs("onAuthStatus", JSONObject().put("message", "Menunggu persetujuan GitHub…"))
                            "slow_down" -> {
                                interval += 5
                                callJs("onAuthStatus", JSONObject().put("message", "GitHub meminta jeda lebih lama…"))
                            }
                            "expired_token" -> throw IllegalStateException("Kode login kedaluwarsa. Ulangi login.")
                            "access_denied" -> throw IllegalStateException("Login ditolak dari GitHub.")
                            "" -> {
                                val token = response.optString("access_token")
                                if (token.isNotBlank()) {
                                    val user = githubApi.verifyToken(token)
                                    githubAuth.saveToken(token)
                                    callJs("onAuthenticated", JSONObject().put("login", user.optString("login")))
                                    return@execute
                                }
                            }
                            else -> throw IllegalStateException(response.optString("error_description", error))
                        }
                    }
                    throw IllegalStateException("Kode login kedaluwarsa. Ulangi login.")
                } catch (e: Exception) {
                    callJs("onGitHubError", JSONObject().put("message", e.message ?: "Login gagal"))
                }
            }
        }

        @JavascriptInterface fun loginWithPat(token: String) {
            executor.execute {
                try {
                    val user = githubApi.verifyToken(token.trim())
                    githubAuth.saveToken(token.trim())
                    callJs("onAuthenticated", JSONObject().put("login", user.optString("login")))
                } catch (e: Exception) {
                    callJs("onGitHubError", JSONObject().put("message", e.message ?: "Token tidak valid"))
                }
            }
        }

        @JavascriptInterface fun logoutGitHub() {
            githubAuth.clearToken()
            githubFileSha = null
            callJs("onLoggedOut", JSONObject())
        }

        @JavascriptInterface fun listGitHubRepos() {
            executor.execute {
                try {
                    val token = requireToken()
                    val repos = githubApi.listRepositories(token)
                    val result = JSONArray()
                    for (i in 0 until repos.length()) {
                        val item = repos.getJSONObject(i)
                        result.put(JSONObject()
                            .put("fullName", item.optString("full_name"))
                            .put("description", item.optString("description"))
                            .put("defaultBranch", item.optString("default_branch", "main"))
                            .put("private", item.optBoolean("private")))
                    }
                    callJs("onRepositories", result)
                } catch (e: Exception) {
                    callJs("onGitHubError", JSONObject().put("message", e.message ?: "Gagal memuat repository"))
                }
            }
        }

        @JavascriptInterface fun loadGitHubTree(owner: String, repo: String, branch: String) {
            executor.execute {
                try {
                    val tree = githubApi.getTree(requireToken(), owner, repo, branch)
                    val result = JSONArray()
                    for (i in 0 until tree.length()) {
                        val item = tree.getJSONObject(i)
                        if (item.optString("type") == "blob" || item.optString("type") == "tree") {
                            result.put(JSONObject()
                                .put("path", item.optString("path"))
                                .put("type", item.optString("type"))
                                .put("sha", item.optString("sha")))
                        }
                    }
                    callJs("onRepositoryTree", JSONObject()
                        .put("owner", owner).put("repo", repo).put("branch", branch).put("items", result))
                } catch (e: Exception) {
                    callJs("onGitHubError", JSONObject().put("message", e.message ?: "Gagal memuat file tree"))
                }
            }
        }

        @JavascriptInterface fun openGitHubFile(owner: String, repo: String, path: String, branch: String) {
            executor.execute {
                try {
                    val file = githubApi.getFile(requireToken(), owner, repo, path, branch)
                    githubFileSha = file.sha
                    githubFileOwner = owner
                    githubFileRepo = repo
                    githubFilePath = path
                    githubFileBranch = branch
                    val name = path.substringAfterLast("/")
                    val quotedName = JSONObject.quote(name)
                    val quotedContent = JSONObject.quote(file.content)
                    web.post {
                        web.evaluateJavascript("window.setFileName($quotedName);window.setCode($quotedContent);window.githubFileOpened && window.githubFileOpened()", null)
                    }
                    callJs("onFileLoaded", JSONObject().put("path", path))
                } catch (e: Exception) {
                    callJs("onGitHubError", JSONObject().put("message", e.message ?: "Gagal membuka file"))
                }
            }
        }

        @JavascriptInterface fun commitGitHubFile(message: String, content: String) {
            executor.execute {
                try {
                    if (githubFilePath.isBlank()) throw IllegalStateException("Buka file dari GitHub terlebih dahulu.")
                    val result = githubApi.commitFile(
                        requireToken(), githubFileOwner, githubFileRepo, githubFilePath,
                        githubFileBranch, message, content, githubFileSha
                    )
                    githubFileSha = result.optJSONObject("content")?.optString("sha")
                    callJs("onCommitComplete", JSONObject()
                        .put("commitSha", result.optJSONObject("commit")?.optString("sha") ?: "")
                        .put("path", githubFilePath))
                } catch (e: Exception) {
                    callJs("onGitHubError", JSONObject().put("message", e.message ?: "Commit gagal"))
                }
            }
        }
    }

    private fun requireToken(): String =
        githubAuth.getToken() ?: throw IllegalStateException("Login GitHub terlebih dahulu.")

    private fun callJs(function: String, value: Any) {
        val json = when (value) {
            is JSONObject -> value.toString()
            is JSONArray -> value.toString()
            else -> JSONObject.quote(value.toString())
        }
        runOnUiThread { web.evaluateJavascript("window.MoonzyGitHub && window.MoonzyGitHub.$function($json)", null) }
    }

    private fun injectGitHubPanel() {
        val script = """
            (function(){
              if(document.getElementById('moonzyGithubButton')) return;
              const style=document.createElement('style');
              style.textContent='#moonzyGithubButton{height:36px;padding:0 11px;border-radius:11px;background:#202a38;border:1px solid #354253;color:#e7edf5;font-weight:700;font-size:12px;margin-left:4px}#moonzyGithubPanel{position:fixed;z-index:9999;inset:0;background:#05080dcc;display:none;align-items:center;justify-content:center;padding:14px;font:13px Inter,Arial;color:#e7edf5}#moonzyGithubPanel.show{display:flex}#moonzyGithubPanel .ghbox{width:100%;max-width:520px;max-height:90dvh;overflow:auto;background:#111923;border:1px solid #344253;border-radius:16px;padding:16px;box-shadow:0 18px 50px #0009}#moonzyGithubPanel h3{margin:0 0 12px;font-size:16px}#moonzyGithubPanel input{width:100%;box-sizing:border-box;background:#0a111a;border:1px solid #344253;color:#fff;padding:11px;border-radius:9px;margin:5px 0 9px}#moonzyGithubPanel button{background:#253449;color:#edf4fc;border:1px solid #3a4c62;border-radius:9px;padding:10px;margin:3px;font-size:12px}#moonzyGithubPanel .ghprimary{background:#315b88;border-color:#4776a8}#moonzyGithubPanel .ghmuted{color:#9eafc2;font-size:11px}#moonzyGithubPanel .ghlist{max-height:35vh;overflow:auto;margin-top:10px}#moonzyGithubPanel .ghitem{display:block;width:100%;text-align:left;margin:4px 0;padding:11px}#moonzyGithubPanel .ghrow{display:flex;gap:6px}#moonzyGithubPanel .ghrow input{flex:1;min-width:0}#moonzyGithubPanel #ghStatus{white-space:pre-wrap;color:#a9c8e8;margin:8px 0}';
              document.head.appendChild(style);
              const btn=document.createElement('button');btn.id='moonzyGithubButton';btn.textContent='GitHub';btn.onclick=()=>window.MoonzyGitHubUI.open();
              const top=document.querySelector('.top');if(top)top.appendChild(btn);
              const panel=document.createElement('div');panel.id='moonzyGithubPanel';
              panel.innerHTML='<div class="ghbox"><div style="display:flex;align-items:center;justify-content:space-between"><h3>GitHub — MoonzyCode</h3><button onclick="MoonzyGitHubUI.close()">Close</button></div><div id="ghLogin"><p class="ghmuted">Hubungkan akun GitHub untuk membuka repository dan commit file.</p><button class="ghprimary" onclick="MoonzyGitHubUI.device()">Login dengan Device Flow</button><div id="ghDevice" style="display:none"><p>Kode perangkat:</p><h2 id="ghCode" style="letter-spacing:2px"></h2><button onclick="Android.openExternal(document.getElementById(\'ghVerify\').textContent)">Buka GitHub</button><p id="ghVerify" class="ghmuted">https://github.com/login/device</p></div><p class="ghmuted">Atau masukkan Personal Access Token (PAT) di bawah. Token hanya disimpan terenkripsi di perangkat.</p><input id="ghPat" type="password" autocomplete="off" placeholder="github_pat_…"><button class="ghprimary" onclick="MoonzyGitHubUI.pat()">Verify & Login</button></div><div id="ghConnected" style="display:none"><p id="ghAccount" class="ghmuted"></p><div class="ghrow"><button class="ghprimary" onclick="MoonzyGitHubUI.repos()">Refresh repositories</button><button onclick="Android.logoutGitHub()">Logout</button></div><div id="ghRepos" class="ghlist"></div><div id="ghTreeArea" style="display:none"><p id="ghRepoTitle"></p><div id="ghTree" class="ghlist"></div><input id="ghCommitMessage" placeholder="Commit message"><button class="ghprimary" onclick="MoonzyGitHubUI.commit()">Commit editor file</button></div></div><div id="ghStatus"></div></div>';
              document.body.appendChild(panel);
              window.MoonzyGitHubUI={
                open(){panel.classList.add('show');},
                close(){panel.classList.remove('show');},
                device(){document.getElementById('ghStatus').textContent='Meminta kode login…';Android.beginGitHubLogin();},
                pat(){const t=document.getElementById('ghPat').value.trim();if(!t)return this.status('Masukkan PAT terlebih dahulu.');Android.loginWithPat(t);},
                status(s){document.getElementById('ghStatus').textContent=s;},
                repos(){document.getElementById('ghStatus').textContent='Memuat repository…';Android.listGitHubRepos();},
                tree(owner,repo,branch){window.ghSelected={owner,repo,branch};document.getElementById('ghRepoTitle').textContent=owner+'/'+repo+' · '+branch;document.getElementById('ghTreeArea').style.display='block';Android.loadGitHubTree(owner,repo,branch);},
                commit(){const msg=document.getElementById('ghCommitMessage').value.trim();if(!msg)return this.status('Isi commit message.');const content=document.getElementById('src')?.value||'';Android.commitGitHubFile(msg,content);},
              };
              window.MoonzyGitHub={
                onDeviceCode(d){document.getElementById('ghDevice').style.display='block';document.getElementById('ghCode').textContent=d.userCode;document.getElementById('ghVerify').textContent=d.verificationUri;this.onAuthStatus({message:'Masukkan kode tersebut di halaman GitHub. Login akan terdeteksi otomatis.'});},
                onAuthStatus(d){MoonzyGitHubUI.status(d.message);},
                onAuthenticated(d){document.getElementById('ghLogin').style.display='none';document.getElementById('ghConnected').style.display='block';document.getElementById('ghAccount').textContent='Terhubung sebagai @'+d.login;MoonzyGitHubUI.status('Login berhasil.');MoonzyGitHubUI.repos();},
                onLoggedOut(){document.getElementById('ghConnected').style.display='none';document.getElementById('ghLogin').style.display='block';MoonzyGitHubUI.status('Logout berhasil.');},
                onRepositories(items){const root=document.getElementById('ghRepos');root.replaceChildren();items.forEach(r=>{const b=document.createElement('button');b.className='ghitem';b.textContent=(r.private?'🔒 ':'')+r.fullName+'  ·  '+r.defaultBranch;b.onclick=()=>MoonzyGitHubUI.tree(r.fullName.split('/')[0],r.fullName.split('/')[1],r.defaultBranch);root.appendChild(b);});MoonzyGitHubUI.status(items.length+' repository dimuat.');},
                onRepositoryTree(d){const root=document.getElementById('ghTree');root.replaceChildren();d.items.forEach(f=>{const b=document.createElement('button');b.className='ghitem';b.textContent=(f.type==='tree'?'📁 ':'📄 ')+f.path;b.disabled=f.type!=='blob';if(f.type==='blob')b.onclick=()=>{MoonzyGitHubUI.status('Membuka '+f.path+'…');Android.openGitHubFile(d.owner,d.repo,f.path,d.branch);};root.appendChild(b);});MoonzyGitHubUI.status(d.items.length+' item ditemukan. File dapat dibuka, folder ditampilkan sebagai daftar tree.');},
                onFileLoaded(d){MoonzyGitHubUI.status('File dibuka di editor: '+d.path);},
                onCommitComplete(d){MoonzyGitHubUI.status('Commit berhasil: '+d.path+' · '+d.commitSha.slice(0,7));},
                onGitHubError(d){MoonzyGitHubUI.status('Error: '+d.message);}
              };
              if(window.Android && window.Android.hasGitHubSession){} 
            })();
        """.trimIndent()
        web.evaluateJavascript(script, null)
        if (githubAuth.getToken() != null) {
            web.evaluateJavascript(
                "window.MoonzyGitHubUI && window.MoonzyGitHubUI.open();window.MoonzyGitHub && window.MoonzyGitHub.onAuthenticated({login:'akun tersimpan'});",
                null
            )
        }
    }

    private fun launchOpen() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, openRequest)
    }

    private fun saveContent(content: String, name: String) {
        val uri = currentUri
        if (uri == null) {
            pendingSave = content
            pendingSaveName = name
            launchSaveAs()
        } else writeToUri(uri, content)
    }

    private fun launchSaveAs() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/plain"
            putExtra(Intent.EXTRA_TITLE, pendingSaveName)
        }
        startActivityForResult(intent, saveRequest)
    }

    private fun writeToUri(uri: Uri, content: String) {
        try {
            contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(content) }
            toast("File saved")
        } catch (e: Exception) { toast("Save failed: ${e.message}") }
    }

    private fun runSafeCommand(raw: String) {
        val command = raw.trim()
        val output = when {
            command == "help" -> "Safe commands: help, clear, pwd, whoami, date, echo <text>"
            command == "clear" -> "__CLEAR__"
            command == "pwd" -> "/storage/emulated/0"
            command == "whoami" -> "moonzy-user"
            command == "date" -> SimpleDateFormat("EEE MMM dd HH:mm:ss z yyyy", Locale.getDefault()).format(Date())
            command == "ls" -> "Use Explorer → Open to browse files on your device."
            command.startsWith("echo ") -> command.removePrefix("echo ")
            command.isEmpty() -> ""
            else -> "Command not available in the safe built-in terminal. Type 'help'."
        }
        val quoted = JSONObject.quote(output)
        web.evaluateJavascript("window.appendTerminal($quoted)", null)
    }

    private fun launchSaveAs() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/plain"
            putExtra(Intent.EXTRA_TITLE, pendingSaveName)
        }
        startActivityForResult(intent, saveRequest)
    }

    @Deprecated("Deprecated for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data!!
        try {
            contentResolver.takePersistableUriPermission(uri, data.flags and
                (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION))
        } catch (_: Exception) { }
        if (requestCode == openRequest) {
            currentUri = uri
            try {
                val content = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "opened-file.txt"
                web.evaluateJavascript("window.setCode(${JSONObject.quote(content)});window.setFileName(${JSONObject.quote(name)})", null)
                toast("File opened")
            } catch (e: Exception) { toast("Open failed: ${e.message}") }
        } else if (requestCode == saveRequest) {
            currentUri = uri
            writeToUri(uri, pendingSave)
            pendingSave = ""
            pendingSaveName = "untitled.txt"
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        executor.shutdownNow()
        web.destroy()
        super.onDestroy()
    }
}
