package app.nicecard.tavern

import java.io.FilterInputStream
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class LibraryRestorePhase { Reading, Cancelling, Saving, Cancelled }

data class LibraryRestoreProgress(
    val processed: Int = 0,
    val phase: LibraryRestorePhase = LibraryRestorePhase.Reading,
)

data class LibraryRestoreNotice(
    val source: ChatMigrationSource?,
    val addsChats: Boolean,
    val libraryItemsOnly: Boolean = false,
) {
    val fromSillyTavern: Boolean get() = source == ChatMigrationSource.SillyTavern
}

class LibraryRestoreCancelled : CancellationException()

class LibraryRestoreTask(overview: LibraryBackupOverview, selective: Boolean = false) {
    val total = if (selective) 0 else overview.chatCount + overview.savedCardCount + overview.openingTemplateCount
    private val mutableProgress = MutableStateFlow(LibraryRestoreProgress())
    val progress = mutableProgress.asStateFlow()

    fun cancel() {
        mutableProgress.update {
            if (it.phase == LibraryRestorePhase.Reading) it.copy(phase = LibraryRestorePhase.Cancelling) else it
        }
    }

    fun markCancelled() = changePhase(LibraryRestorePhase.Cancelling, LibraryRestorePhase.Cancelled)

    fun entryProcessed() {
        mutableProgress.update {
            if (it.phase == LibraryRestorePhase.Reading) it.copy(processed = it.processed + 1) else it
        }
        checkCancellation()
    }

    // Cancellation and publication compete for the same state transition.
    fun beginSaving() {
        changePhase(LibraryRestorePhase.Reading, LibraryRestorePhase.Saving)
        checkCancellation()
    }

    private fun changePhase(from: LibraryRestorePhase, to: LibraryRestorePhase) {
        mutableProgress.update { if (it.phase == from) it.copy(phase = to) else it }
    }

    private fun checkCancellation() {
        if (mutableProgress.value.phase == LibraryRestorePhase.Cancelling) throw LibraryRestoreCancelled()
    }

    fun checkedInput(source: InputStream): InputStream = object : FilterInputStream(source) {
        override fun read(): Int {
            checkCancellation()
            return super.read()
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            checkCancellation()
            return super.read(buffer, offset, length)
        }
    }
}
