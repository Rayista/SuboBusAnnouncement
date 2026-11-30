package org.rayista.subobus.share

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import org.rayista.subobus.MainActivity
import org.rayista.subobus.R
import java.io.File

/**
 * 接收其它 App（例如车机自带的文件管理器）通过“分享”发来的文件。
 *
 * 部分车机的文件管理器不支持 OPEN_DOCUMENT，但都支持“分享到”，
 * 所以这里给四种导入各提供一个分享入口：
 * 一键导入 / 导入线路 ZIP / 导入音频 ZIP / 导入 audiolist.csv。
 *
 * 收到文件后先复制到应用缓存（这时读取授权一定有效），再交给主界面导入，
 * 避免 Activity 切换后 URI 授权失效。
 */
abstract class ShareImportActivity : Activity() {

    /** 本次分享对应哪种导入。 */
    protected abstract val scope: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val uri = sharedUri(intent)
        val cached = uri?.let { cacheSharedFile(it) }
        if (cached == null) {
            Toast.makeText(this, getString(R.string.share_failed), Toast.LENGTH_LONG).show()
            finish()
            return
        }

        startActivity(
            Intent(this, MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                putExtra(EXTRA_FILE, cached.absolutePath)
                putExtra(EXTRA_SCOPE, scope)
            }
        )
        finish()
    }

    private fun sharedUri(intent: Intent?): Uri? {
        if (intent == null) return null
        val stream = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        if (stream != null) return stream
        // 少数文件管理器会把 URI 当字符串塞进 EXTRA_STREAM
        intent.getStringExtra(Intent.EXTRA_STREAM)?.let { return Uri.parse(it) }
        return intent.data
    }

    /** 把分享进来的文件复制到 cache/share_import，返回本地文件。 */
    private fun cacheSharedFile(uri: Uri): File? = try {
        val dir = File(cacheDir, "share_import")
        // 只保留本次分享的文件，避免缓存越积越多
        dir.listFiles()?.forEach { if (it.isFile) it.delete() }
        dir.mkdirs()

        val rawName = queryName(uri) ?: "shared_${System.currentTimeMillis()}"
        val safeName = rawName.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val target = File(dir, safeName)

        contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
        if (target.exists() && target.length() > 0) target else null
    } catch (_: Exception) {
        null
    }

    private fun queryName(uri: Uri): String? = try {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    } catch (_: Exception) {
        null
    }

    companion object {
        const val EXTRA_FILE = "org.rayista.subobus.extra.SHARE_FILE"
        const val EXTRA_SCOPE = "org.rayista.subobus.extra.SHARE_SCOPE"

        const val SCOPE_ALL = "all"
        const val SCOPE_ROUTES = "routes"
        const val SCOPE_AUDIO = "audio"
        const val SCOPE_RULES = "rules"
    }
}

/** “分享到 → 一键导入（整合 ZIP）”。 */
class ShareImportAllActivity : ShareImportActivity() {
    override val scope: String = SCOPE_ALL
}

/** “分享到 → 导入线路 ZIP”。 */
class ShareImportRoutesActivity : ShareImportActivity() {
    override val scope: String = SCOPE_ROUTES
}

/** “分享到 → 导入音频 ZIP”。 */
class ShareImportAudioActivity : ShareImportActivity() {
    override val scope: String = SCOPE_AUDIO
}

/** “分享到 → 导入 audiolist.csv”。 */
class ShareImportRulesActivity : ShareImportActivity() {
    override val scope: String = SCOPE_RULES
}
