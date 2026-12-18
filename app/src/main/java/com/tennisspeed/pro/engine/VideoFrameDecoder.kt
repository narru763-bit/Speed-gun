package com.tennisspeed.pro.engine

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import com.tennisspeed.pro.data.VideoMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class VideoFrameDecoder(
    private val context: Context,
    private val uri: Uri
) {
    private val retriever = MediaMetadataRetriever()
    private val frameCache = object : LruCache<Long, Bitmap>(24) {}
    private var isReleased = false

    val metadata: VideoMetadata

    init {
        retriever.setDataSource(context, uri)
        metadata = extractMetadata()
    }

    private fun extractMetadata(): VideoMetadata {
        val durationMs = retriever.extractMetadata(
            MediaMetadataRetriever.METADATA_KEY_DURATION
        )?.toLongOrNull()?.coerceAtLeast(100L) ?: 1000L

        val rawWidth = retriever.extractMetadata(
            MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
        )?.toIntOrNull() ?: 1080
        val rawHeight = retriever.extractMetadata(
            MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
        )?.toIntOrNull() ?: 1920
        val rotation = retriever.extractMetadata(
            MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION
        )?.toIntOrNull() ?: 0

        val width = if (rotation == 90 || rotation == 270) rawHeight else rawWidth
        val height = if (rotation == 90 || rotation == 270) rawWidth else rawHeight

        var captureFps = retriever.extractMetadata(
            MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE
        )?.toDoubleOrNull()

        var fps = 30.0
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/")) {
                    if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        fps = runCatching {
                            format.getInteger(MediaFormat.KEY_FRAME_RATE).toDouble()
                        }.getOrElse {
                            runCatching {
                                format.getFloat(MediaFormat.KEY_FRAME_RATE).toDouble()
                            }.getOrDefault(30.0)
                        }
                    }
                    if (captureFps == null && format.containsKey(MediaFormat.KEY_CAPTURE_RATE)) {
                        captureFps = runCatching {
                            format.getFloat(MediaFormat.KEY_CAPTURE_RATE).toDouble()
                        }.getOrNull()
                    }
                    // Refine actual FPS from frame timestamps if available
                    extractor.selectTrack(i)
                    val sampleTimes = mutableListOf<Long>()
                    var count = 0
                    while (count < 40) {
                        val t = extractor.sampleTime
                        if (t < 0) break
                        sampleTimes.add(t)
                        extractor.advance()
                        count++
                    }
                    if (sampleTimes.size >= 10) {
                        val sorted = sampleTimes.sorted()
                        val totalUs = sorted.last() - sorted.first()
                        if (totalUs > 0) {
                            val measuredFps = (sorted.size - 1) * 1_000_000.0 / totalUs.toDouble()
                            if (measuredFps in 10.0..480.0) {
                                fps = measuredFps
                            }
                        }
                    }
                    break
                }
            }
        } catch (_: Exception) {
            // Fallback to default 30fps
        } finally {
            runCatching { extractor.release() }
        }

        return VideoMetadata(
            durationMs = durationMs,
            fps = fps,
            captureFps = captureFps,
            width = width,
            height = height
        )
    }

    suspend fun getFrameAtUs(timeUs: Long): Bitmap? = withContext(Dispatchers.IO) {
        if (isReleased) return@withContext null
        val clampedUs = timeUs.coerceIn(0L, metadata.durationMs * 1000L)
        val bucketKey = (clampedUs / 5000L) * 5000L
        frameCache.get(bucketKey)?.let { return@withContext it }

        val bmp = synchronized(retriever) {
            if (isReleased) return@synchronized null
            runCatching {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        clampedUs,
                        MediaMetadataRetriever.OPTION_CLOSEST,
                        1080,
                        1920
                    )
                } else {
                    retriever.getFrameAtTime(clampedUs, MediaMetadataRetriever.OPTION_CLOSEST)
                }
            }.getOrNull()
        }

        if (bmp != null) {
            frameCache.put(bucketKey, bmp)
        }
        bmp
    }

    fun release() {
        isReleased = true
        frameCache.evictAll()
        synchronized(retriever) {
            runCatching { retriever.release() }
        }
    }
}
