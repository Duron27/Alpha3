@file:OptIn(ExperimentalForeignApi::class)

package org.alpha3.launcher.mods.downloader

import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import okio.IOException
import org.alpha3.launcher.libarchive.AE_IFDIR
import org.alpha3.launcher.libarchive.ARCHIVE_EOF
import org.alpha3.launcher.libarchive.ARCHIVE_OK
import org.alpha3.launcher.libarchive.ARCHIVE_WARN
import cnames.structs.archive
import cnames.structs.archive_entry
import org.alpha3.launcher.libarchive.archive_entry_filetype
import org.alpha3.launcher.libarchive.archive_entry_is_encrypted
import org.alpha3.launcher.libarchive.archive_entry_pathname
import org.alpha3.launcher.libarchive.archive_entry_pathname_utf8
import org.alpha3.launcher.libarchive.archive_entry_size
import org.alpha3.launcher.libarchive.archive_error_string
import org.alpha3.launcher.libarchive.archive_format_name
import org.alpha3.launcher.libarchive.archive_read_data
import org.alpha3.launcher.libarchive.archive_read_data_skip
import org.alpha3.launcher.libarchive.archive_read_free
import org.alpha3.launcher.libarchive.archive_read_new
import org.alpha3.launcher.libarchive.archive_read_next_header
import org.alpha3.launcher.libarchive.archive_read_open_filename
import org.alpha3.launcher.libarchive.archive_read_support_filter_all
import org.alpha3.launcher.libarchive.archive_read_support_format_all
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fwrite
import org.alpha3.moddownloader.ArchiveFile
import org.alpha3.moddownloader.ArchiveReader

/** The system's libarchive (declared in src/nativeInterop/cinterop/libarchive.def). */
object LibArchive : ArchiveReader {
    private const val BLOCK_SIZE: ULong = 262_144uL // 256 KiB

    private inline fun <T> open(path: String, block: (CPointer<archive>) -> T): T {
        val a = archive_read_new() ?: throw IOException("libarchive could not start")
        try {
            archive_read_support_filter_all(a)
            archive_read_support_format_all(a)
            if (archive_read_open_filename(a, path, BLOCK_SIZE) != ARCHIVE_OK) throw IOException(error(a, "Cannot open $path"))
            return block(a)
        } finally {
            archive_read_free(a)
        }
    }

    private fun error(a: CPointer<archive>, fallback: String) = archive_error_string(a)?.toKString() ?: fallback

    /** Calls [block] for every item, in order, with the archive positioned at its data. */
    private inline fun forEachItem(a: CPointer<archive>, block: (ArchiveFile) -> Unit) = memScoped {
        val entry = alloc<CPointerVar<archive_entry>>()
        while (true) {
            val result = archive_read_next_header(a, entry.ptr)
            if (result == ARCHIVE_EOF) break
            if (result < ARCHIVE_WARN) throw IOException(error(a, "Damaged archive"))
            val e = entry.value ?: continue
            val path = (archive_entry_pathname_utf8(e) ?: archive_entry_pathname(e))?.toKString() ?: continue
            block(
                ArchiveFile(
                    path = path.replace('\\', '/').trimEnd('/'),
                    isFolder = archive_entry_filetype(e).toInt() == AE_IFDIR,
                    size = archive_entry_size(e),
                    encrypted = archive_entry_is_encrypted(e) == 1,
                )
            )
        }
    }

    override fun formatName(archive: String): String = open(archive) { a ->
        // The format is known once the first header is read
        memScoped {
            val entry = alloc<CPointerVar<archive_entry>>()
            archive_read_next_header(a, entry.ptr)
        }
        archive_format_name(a)?.toKString() ?: "unknown"
    }

    override fun list(archive: String): List<ArchiveFile> = open(archive) { a ->
        val items = ArrayList<ArchiveFile>()
        forEachItem(a) { items += it; archive_read_data_skip(a) }
        items
    }

    override fun extract(archive: String, target: (ArchiveFile) -> String?, onFile: (ArchiveFile) -> Unit, onError: (String) -> Unit) {
        open(archive) { a ->
            val buffer = ByteArray(256 * 1024)
            forEachItem(a) { item ->
                val path = target(item)
                if (path == null) {
                    archive_read_data_skip(a)
                    return@forEachItem
                }
                onFile(item)
                val file = fopen(path, "wb")
                if (file == null) {
                    onError("Cannot write $path")
                    archive_read_data_skip(a)
                    return@forEachItem
                }
                try {
                    buffer.usePinned { pinned ->
                        while (true) {
                            val n = archive_read_data(a, pinned.addressOf(0), buffer.size.toULong())
                            if (n == 0L) break
                            if (n < 0L) {
                                onError("${error(a, "read error")} for ${item.path}")
                                break
                            }
                            if (fwrite(pinned.addressOf(0), 1u, n.toULong(), file) != n.toULong()) {
                                onError("Cannot write $path")
                                break
                            }
                        }
                    }
                } finally {
                    fclose(file)
                }
            }
        }
    }
}

