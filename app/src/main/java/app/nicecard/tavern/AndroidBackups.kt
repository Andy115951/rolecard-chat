package app.nicecard.tavern

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object AndroidBackups {
    @Volatile private var repository: LocalBackups? = null
    private const val JOB_ID = 4156
    // Recheck after a recent manual backup without waiting another full backup interval.
    private const val BACKUP_CHECK_INTERVAL_MS = LOCAL_BACKUP_INTERVAL_MS / 4

    fun get(context: Context): LocalBackups = repository ?: synchronized(this) {
        repository ?: context.applicationContext.let { app ->
            val storage = ChatStorage(app)
            LocalBackups(app.noBackupFilesDir.toPath().resolve("automatic-library-backups"), BackupKey(app)::get) {
                storage.writeLibrary(it, includeDrafts = true)
            }.also { repository = it }
        }
    }

    fun schedule(context: Context, enabled: Boolean) {
        val scheduler = context.getSystemService(JobScheduler::class.java)
        if (!enabled) {
            scheduler.cancel(JOB_ID)
            return
        }
        if (scheduler.getPendingJob(JOB_ID)?.intervalMillis == BACKUP_CHECK_INTERVAL_MS) return
        val info = JobInfo.Builder(JOB_ID, ComponentName(context, LibraryBackupJob::class.java))
            .setPeriodic(BACKUP_CHECK_INTERVAL_MS)
            .setRequiresStorageNotLow(true)
            .setRequiresBatteryNotLow(true)
            .setPersisted(true)
            .build()
        check(scheduler.schedule(info) == JobScheduler.RESULT_SUCCESS)
    }
}

class LibraryBackupJob : JobService() {
    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        running = CoroutineScope(Dispatchers.Main).launch {
            val retry = try {
                AndroidBackups.get(applicationContext).create() == LocalBackupResult.Failed
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                true
            }
            jobFinished(params, retry)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        running = null
        return true
    }
}

private class BackupKey(context: Context) {
    private val prefs = context.getSharedPreferences("automatic-library-backup-key", Context.MODE_PRIVATE)

    fun get(create: (() -> ByteArray)?): ByteArray = synchronized(prefs) {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "nicecard-automatic-library-backup-v1"
        val existingKey = store.getKey(alias, null) as? SecretKey
        val wrapped = prefs.getString("keyset", null)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        if (wrapped != null) {
            val (iv, ciphertext) = wrapped.split(':', limit = 2)
            cipher.init(Cipher.DECRYPT_MODE, requireNotNull(existingKey), GCMParameterSpec(128, decode(iv)))
            return@synchronized cipher.doFinal(decode(ciphertext))
        }
        val generate = requireNotNull(create)
        val key = existingKey ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build())
            generateKey()
        }
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val data = generate()
        try {
            val value = "${encode(cipher.iv)}:${encode(cipher.doFinal(data))}"
            check(prefs.edit().putString("keyset", value).commit())
            data
        } catch (failure: Exception) {
            data.fill(0)
            throw failure
        }
    }

    private fun decode(value: String): ByteArray = Base64.decode(value, Base64.NO_WRAP)
    private fun encode(value: ByteArray): String = Base64.encodeToString(value, Base64.NO_WRAP)
}
