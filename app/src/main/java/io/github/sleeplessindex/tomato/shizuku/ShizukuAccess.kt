package io.github.sleeplessindex.tomato.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.sleeplessindex.tomato.data.FileOps
import rikka.shizuku.Shizuku
import java.io.IOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

enum class ShizukuStatus { Unavailable, NeedsPermission, Connecting, Ready }

object ShizukuAccess {
    private const val REQUEST_CODE = 4101
    private const val SERVICE_VERSION = 1
    private const val CONNECT_TIMEOUT_SECONDS = 8L
    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

    var status by mutableStateOf(ShizukuStatus.Unavailable)
        private set

    @Volatile
    private var service: IFileService? = null

    @Volatile
    private var pending: CompletableFuture<IFileService>? = null

    private var packageName: String? = null
    private var initialized = false
    private val lock = Any()

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder?) {
            if (binder == null || !binder.pingBinder()) return
            val connected = IFileService.Stub.asInterface(binder)
            service = connected
            pending?.complete(connected)
            status = ShizukuStatus.Ready
        }

        override fun onServiceDisconnected(name: ComponentName) {
            service = null
            pending = null
            refresh()
        }
    }

    fun init(context: Context) {
        synchronized(lock) {
            if (initialized) return
            initialized = true
            packageName = context.packageName
        }
        Shizuku.addBinderReceivedListenerSticky { refresh() }
        Shizuku.addBinderDeadListener {
            service = null
            pending = null
            refresh()
        }
        Shizuku.addRequestPermissionResultListener { _, _ -> refresh() }
        refresh()
    }

    fun fileOps(): FileOps = ShizukuFileOps { obtain() }

    fun refresh() {
        synchronized(lock) {
            status = runCatching { resolve() }.getOrDefault(ShizukuStatus.Unavailable)
        }
    }

    fun requestPermission() {
        runCatching {
            if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(REQUEST_CODE)
            }
        }
    }

    fun launchShizuku(context: Context): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE) ?: return false
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    private fun resolve(): ShizukuStatus {
        if (!Shizuku.pingBinder() || Shizuku.isPreV11()) {
            service = null
            pending = null
            return ShizukuStatus.Unavailable
        }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            return ShizukuStatus.NeedsPermission
        }
        if (service != null) return ShizukuStatus.Ready
        if (pending == null) bind()
        return ShizukuStatus.Connecting
    }

    private fun bind() {
        val future = CompletableFuture<IFileService>()
        pending = future
        try {
            val args = Shizuku.UserServiceArgs(ComponentName(checkNotNull(packageName), FileService::class.java.name))
                .processNameSuffix("files")
                .daemon(false)
                .version(SERVICE_VERSION)
            Shizuku.bindUserService(args, connection)
        } catch (e: Throwable) {
            pending = null
            throw e
        }
    }

    private fun obtain(): IFileService {
        service?.let { return it }
        refresh()
        service?.let { return it }
        when (status) {
            ShizukuStatus.Unavailable -> throw IOException("Shizuku isn't running")
            ShizukuStatus.NeedsPermission -> throw IOException("Shizuku access hasn't been granted")
            else -> Unit
        }
        val future = pending ?: throw IOException("Shizuku isn't ready")
        return try {
            future.get(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        } catch (e: Exception) {
            throw IOException("Couldn't connect to Shizuku", e)
        }
    }
}
