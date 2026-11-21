package com.example.inventary.ui.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.canhub.cropper.CropImageOptions
import com.canhub.cropper.CropImageView
import com.example.inventary.data.remote.SupabaseModule
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

object ImageUploadHelper {
    const val MAX_IMAGE_BYTES = 5 * 1024 * 1024L // 5 MB

    fun createPrivateCacheUri(context: Context): Uri {
        val tempDir = File(context.cacheDir, "crop_temp").apply { if (!exists()) mkdirs() }
        val tempFile = File(tempDir, "crop_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.webp")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
    }

    fun clearCropCache(context: Context) {
        runCatching {
            val tempDir = File(context.cacheDir, "crop_temp")
            if (tempDir.exists()) {
                tempDir.listFiles()?.forEach { it.delete() }
            }
            context.cacheDir.listFiles()?.filter {
                it.name.startsWith("cropped") || it.name.startsWith("crop_")
            }?.forEach { it.delete() }
        }
    }

    fun buildCropOptions(
        context: Context,
        aspectRatioX: Int = 1,
        aspectRatioY: Int = 1,
        title: String = "Recortar imagen"
    ): CropImageOptions {
        return CropImageOptions().apply {
            this.cropShape = CropImageView.CropShape.RECTANGLE
            this.guidelines = CropImageView.Guidelines.ON
            this.aspectRatioX = aspectRatioX
            this.aspectRatioY = aspectRatioY
            this.fixAspectRatio = true
            this.activityTitle = title
            this.cropMenuCropButtonTitle = "Guardar"
            this.toolbarColor = Color.parseColor("#0F172A")
            this.toolbarTitleColor = Color.WHITE
            this.toolbarBackButtonColor = Color.WHITE
            this.activityMenuIconColor = Color.WHITE
        }
    }

    fun getFileSize(context: Context, uri: Uri): Long {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex != -1 && cursor.moveToFirst()) {
                    cursor.getLong(sizeIndex)
                } else null
            }
        }.getOrNull() ?: runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
        }.getOrNull() ?: 0L
    }

    fun isWithinSizeLimit(context: Context, uri: Uri): Boolean {
        val size = getFileSize(context, uri)
        return size <= 0L || size <= MAX_IMAGE_BYTES
    }

    fun validateImageSize(context: Context, uri: Uri): Result<Unit> {
        val size = getFileSize(context, uri)
        return if (size > MAX_IMAGE_BYTES) {
            Result.failure(IllegalArgumentException("El archivo supera el límite permitido de 5 MB"))
        } else {
            Result.success(Unit)
        }
    }

    suspend fun readAndCompressImage(
        context: Context,
        uri: Uri,
        maxWidth: Int = 512,
        maxHeight: Int = 512,
        quality: Int = 85
    ): ByteArray? = runCatching {
        compressToWebp(context, uri, maxWidth, maxHeight, quality)
    }.getOrNull()

    suspend fun compressToWebp(
        context: Context,
        uri: Uri,
        maxWidth: Int = 512,
        maxHeight: Int = 512,
        quality: Int = 85
    ): ByteArray = withContext(Dispatchers.IO) {
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("No se pudo abrir el stream de la imagen")
        val originalBitmap = BitmapFactory.decodeStream(inputStream)
        inputStream.close()

        val width = originalBitmap.width
        val height = originalBitmap.height
        val ratio = minOf(maxWidth.toFloat() / width, maxHeight.toFloat() / height, 1.0f)
        val targetWidth = (width * ratio).toInt()
        val targetHeight = (height * ratio).toInt()

        val resizedBitmap = if (ratio < 1.0f) {
            Bitmap.createScaledBitmap(originalBitmap, targetWidth, targetHeight, true)
        } else {
            originalBitmap
        }

        val outputStream = ByteArrayOutputStream()
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        resizedBitmap.compress(format, quality, outputStream)
        outputStream.toByteArray()
    }

    suspend fun uploadToBucket(
        supabase: SupabaseClient = SupabaseModule.client,
        bucket: String,
        path: String,
        data: ByteArray
    ): Result<String> = runCatching {
        supabase.storage[bucket].upload(path, data) {
            upsert = true
        }
        val publicUrl = supabase.storage[bucket].publicUrl(path)
        "$publicUrl?v=${System.currentTimeMillis()}"
    }
}
