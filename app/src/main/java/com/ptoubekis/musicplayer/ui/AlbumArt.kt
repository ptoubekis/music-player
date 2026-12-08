package com.ptoubekis.musicplayer.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.widget.ImageView
import coil3.SingletonImageLoader
import coil3.load
import coil3.request.Disposable
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.request.error
import coil3.request.fallback
import coil3.request.placeholder
import coil3.toBitmap
import com.ptoubekis.musicplayer.R
import com.ptoubekis.musicplayer.data.Album

/**
 * Asynchronous, cached album-art loading. Decoding happens off the main thread and images are
 * downsampled to the size of the target view.
 */
object AlbumArt {

    /** Max dimension (px) of bitmaps returned by [loadBitmap]. */
    private const val BITMAP_SIZE = 1024

    fun interface BitmapCallback {
        /** Called on the main thread; [bitmap] is null when there is no album art. */
        fun onResult(bitmap: Bitmap?)
    }

    /**
     * Loads the album art into [view], showing the default CD drawable while loading or when
     * there is no art. Any previous request on the same view is cancelled, so this is safe to
     * call from `onBindViewHolder`.
     */
    @JvmStatic
    fun load(view: ImageView, uri: Uri?): Disposable =
        view.load(uri) {
            placeholder(R.drawable.album_art_sample)
            error(R.drawable.album_art_sample)
            fallback(R.drawable.album_art_sample)
            crossfade(false)
        }

    @JvmStatic
    fun load(view: ImageView, albumId: Long): Disposable =
        load(view, Album.getAlbumArtUri(albumId))

    /**
     * Loads the album art as a software [Bitmap] (usable with Palette). The callback is not
     * invoked if the returned [Disposable] is disposed first.
     */
    @JvmStatic
    fun loadBitmap(context: Context, uri: Uri?, callback: BitmapCallback): Disposable {
        val request = ImageRequest.Builder(context)
            .data(uri)
            .size(BITMAP_SIZE)
            .allowHardware(false)
            .target(
                onSuccess = { image -> callback.onResult(image.toBitmap()) },
                onError = { callback.onResult(null) },
            )
            .build()
        return SingletonImageLoader.get(context).enqueue(request)
    }
}
