package com.malfreyt.alexandre.hamigo.platform

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.malfreyt.alexandre.hamigo.Wrapped
import com.malfreyt.alexandre.hamigo.WrappedPoster
import com.malfreyt.alexandre.hamigo.stories
import kotlinx.coroutines.*
import java.io.File
import java.io.OutputStream
import java.util.UUID

/** Export the open snapshot, even if a sync finishes while the user is reading. */
internal class WrappedExport(private val data: Wrapped) {
    val stories = data.stories()
    private val prefix = "Hamigo-Wrapped-${data.through.year}"
    private fun write(index: Int, stream: OutputStream) {
        val image = WrappedPoster(data, stories[index]).render(index, stories.size)
        try {
            check(image.compress(Bitmap.CompressFormat.PNG, 100, stream))
        } finally { image.recycle() }
    }

    suspend fun shareFile(context: Context, index: Int): File = withContext(Dispatchers.IO) {
        val file = NativeShare.newFile(context, "$prefix-${index+1}-", ".png")
        try {
            file.outputStream().use { write(index,it) }
            file
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    /** Keep only one bitmap alive. Delete only rows created by this request on a partial failure. */
    @Suppress("DEPRECATION")
    suspend fun save(context: Context, indices: IntRange): List<Uri> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val batch = UUID.randomUUID().toString().take(8)
        val result = mutableListOf<Uri>()
        val path = "${Environment.DIRECTORY_PICTURES}/Hamigo"
        try {
            for (i in indices) {
                ensureActive()
                val name = "$prefix-$batch-0${i+1}.png"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME,name)
                    put(MediaStore.Images.Media.MIME_TYPE,"image/png")
                    if (Build.VERSION.SDK_INT >= 29) {
                        put(MediaStore.Images.Media.RELATIVE_PATH,path)
                        put(MediaStore.Images.Media.IS_PENDING,1)
                    } else {
                        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),"Hamigo")
                        check(dir.isDirectory || dir.mkdirs())
                        put(MediaStore.Images.Media.DATA,File(dir,name).absolutePath)
                    }
                }
                val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values))
                result.add(uri)
                checkNotNull(resolver.openOutputStream(uri)).use { write(i,it) }
            }
            if (Build.VERSION.SDK_INT >= 29) {
                val publish = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING,0) }
                for (uri in result) check(resolver.update(uri,publish,null,null)==1)
            }
            result
        } catch (e: Exception) {
            result.forEach { uri -> runCatching { resolver.delete(uri,null,null) } }
            throw e
        }
    }
}
