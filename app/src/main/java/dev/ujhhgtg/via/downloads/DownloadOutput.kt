package dev.ujhhgtg.via.downloads

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.util.Log
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/**
 * Buffered sequential & thread-safe positional (`pwrite`) download sink supporting both
 * local `file://` paths and Android MediaStore/SAF `content://` descriptors.
 */
internal abstract class DownloadOutput : OutputStream() {
    abstract fun length(): Long
    abstract fun resize(value: Long)
    abstract fun seek(value: Long)
    open fun writeAt(position: Long, bytes: ByteArray, offset: Int, length: Int) {
        synchronized(this) {
            seek(position)
            write(bytes, offset, length)
        }
    }
    abstract fun sync()
    override fun write(value: Int) = write(byteArrayOf(value.toByte()), 0, 1)

    protected fun writeFullyAt(channel: FileChannel, position: Long, bytes: ByteArray, offset: Int, length: Int) {
        val buf = ByteBuffer.wrap(bytes, offset, length)
        var pos = position
        while (buf.hasRemaining()) {
            val written = channel.write(buf, pos)
            if (written <= 0) throw IOException("Short positional write at $pos")
            pos += written
        }
    }

    private class Local(file: File) : DownloadOutput() {
        private val access = RandomAccessFile(file, "rw")
        private val channel: FileChannel = access.channel
        private val stream = BufferedOutputStream(FileOutputStream(access.fd))

        override fun length(): Long = access.length()
        override fun resize(value: Long) {
            if (value <= 0L) {
                access.setLength(0L)
                return
            }
            val current = access.length()
            if (value > current) {
                val usable = runCatching { access.fd }.getOrNull()?.let { fd ->
                    runCatching { Os.fstatvfs(fd) }.getOrNull()?.let { it.f_bavail * it.f_bsize }
                }
                if (usable != null && usable < value - current) {
                    throw IOException("write failed: ENOSPC (No space left on device)")
                }
            }
            access.setLength(value)
        }

        override fun seek(value: Long) {
            stream.flush()
            access.seek(value)
        }

        override fun write(bytes: ByteArray, offset: Int, length: Int) = stream.write(bytes, offset, length)

        override fun writeAt(position: Long, bytes: ByteArray, offset: Int, length: Int) {
            writeFullyAt(channel, position, bytes, offset, length)
        }

        override fun sync() {
            stream.flush()
            access.fd.sync()
        }

        override fun close() {
            runCatching { stream.flush() }
            runCatching { access.close() }
        }
    }

    private class Content(private val asset: AssetFileDescriptor) : DownloadOutput() {
        private val descriptor = asset.fileDescriptor
        private val fileStream = FileOutputStream(descriptor)
        private val channel: FileChannel = fileStream.channel
        private val stream = BufferedOutputStream(fileStream)

        override fun length(): Long = runCatching { channel.size() }
            .getOrElse { runCatching { Os.fstat(descriptor).st_size }.getOrElse { asset.length.coerceAtLeast(0L) } }

        override fun resize(value: Long) {
            val current = length()
            if (value > current) {
                val usable = runCatching { Os.fstatvfs(descriptor) }.getOrNull()?.let { it.f_bavail * it.f_bsize }
                if (usable != null && usable < value - current) {
                    throw IOException("write failed: ENOSPC (No space left on device)")
                }
            }
            try {
                if (value == 0L) {
                    Os.ftruncate(descriptor, 0L)
                } else {
                    Os.posix_fallocate(descriptor, 0L, value)
                }
            } catch (e: ErrnoException) {
                if (e.errno == OsConstants.ENOSPC || e.errno == OsConstants.EIO) {
                    throw IOException("Preallocation failed: ${e.message}", e)
                }
                // FUSE / MediaStore / SAF providers often reject posix_fallocate or large ftruncate;
                // positional pwrite automatically extends the file as chunks arrive.
                try {
                    if (value == 0L) Os.ftruncate(descriptor, 0L)
                } catch (t: ErrnoException) {
                    if (t.errno == OsConstants.ENOSPC || t.errno == OsConstants.EIO) {
                        throw IOException("Truncate failed: ${t.message}", t)
                    }
                    Log.d("ViaDownloads", "Skipping unsupported content resize($value): ${t.message}")
                }
            } catch (e: Exception) {
                Log.d("ViaDownloads", "Skipping content resize($value): ${e.message}")
            }
        }

        override fun seek(value: Long) {
            stream.flush()
            try {
                channel.position(value)
            } catch (failure: IOException) {
                try {
                    Os.lseek(descriptor, value, OsConstants.SEEK_SET)
                } catch (e: Exception) {
                    throw IOException(e)
                }
            }
        }

        override fun write(bytes: ByteArray, offset: Int, length: Int) = stream.write(bytes, offset, length)

        override fun writeAt(position: Long, bytes: ByteArray, offset: Int, length: Int) {
            writeFullyAt(channel, position, bytes, offset, length)
        }

        override fun sync() {
            stream.flush()
            runCatching { descriptor.sync() }.onFailure {
                // Some SAF document providers do not support fsync on virtual fds.
                if ((it as? ErrnoException)?.errno == OsConstants.ENOSPC) throw IOException(it)
            }
        }

        override fun close() {
            runCatching { stream.flush() }
            runCatching { fileStream.close() }
            runCatching { asset.close() }
        }
    }

    companion object {
        fun open(context: Context, record: DownloadRecord): DownloadOutput {
            val uri = record.fileUri
            if (uri?.path == null) throw IllegalArgumentException("File uri can not be null or empty")
            if (uri.scheme == "file") {
                return Local(File(uri.path!!))
            }
            return Content(
                context.contentResolver.openAssetFileDescriptor(uri, "rw", null)
                    ?: throw FileNotFoundException("Unable to create stream"),
            )
        }
    }
}
