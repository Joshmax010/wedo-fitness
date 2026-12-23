package com.example.nutrition.ui.share

import android.app.Activity
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/**
 * 周报分享图片导出工具 —— 负责写入缓存、调起系统分享（微信/朋友圈/QQ）与保存相册
 */
object WeeklyShareExporter {

    private const val CACHE_SUBDIR = "shared_reports"

    fun buildFileName(weekRange: String, style: ShareCardStyle): String {
        val safeRange = weekRange.replace(Regex("[^0-9A-Za-z._-]"), "_").trim('_')
        val styleSlug = styleSlug(style)
        return "WeDo_Weekly_${safeRange.ifBlank { "report" }}_$styleSlug.png"
    }

    fun buildDailyFileName(dateStr: String, style: ShareCardStyle): String {
        val safeDate = dateStr.replace(Regex("[^0-9A-Za-z._-]"), "_").trim('_')
        val styleSlug = styleSlug(style)
        return "WeDo_Daily_${safeDate.ifBlank { "today" }}_$styleSlug.png"
    }

    private fun styleSlug(style: ShareCardStyle): String = when (style) {
        ShareCardStyle.APPLE_LIGHT -> "light"
        ShareCardStyle.FOREST_POSTER -> "poster"
        ShareCardStyle.DARK_MINIMAL -> "dark"
    }

    /**
     * 将 Bitmap 写入 cacheDir/shared_reports 并返回 FileProvider Uri（无需存储权限）
     */
    fun writeShareImageToCache(
        context: Context,
        bitmap: Bitmap,
        style: ShareCardStyle,
        weekRange: String
    ): Uri? = writeImageToCache(context, bitmap, buildFileName(weekRange, style))

    /**
     * 通用分享图缓存写入入口（供周报、今日打卡复用）
     */
    fun writeImageToCache(
        context: Context,
        bitmap: Bitmap,
        fileName: String
    ): Uri? {
        return try {
            val dir = File(context.cacheDir, CACHE_SUBDIR).apply {
                if (!exists()) mkdirs()
            }
            // 清理旧的临时分享图，避免缓存堆积
            dir.listFiles()?.forEach { old ->
                if (old.isFile) old.delete()
            }
            val file = File(dir, fileName)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 调起系统分享面板，支持直接分享到微信、朋友圈、QQ 等应用
     */
    fun shareImage(context: Context, uri: Uri): Boolean {
        return try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("WeDo 营养周报", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "分享周报图片").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * 保存分享图片至系统相册 Pictures/WeDo（Android 10+ 无需运行时权限）
     */
    fun saveImageToGallery(
        context: Context,
        bitmap: Bitmap,
        fileName: String
    ): Result<String> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/WeDo")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return Result.failure(IllegalStateException("无法创建相册文件"))
                try {
                    val stream = resolver.openOutputStream(uri)
                        ?: throw IllegalStateException("无法打开相册写入流")
                    stream.use { out ->
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                            throw IllegalStateException("图片编码失败")
                        }
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    Result.success("Pictures/WeDo/$fileName")
                } catch (e: Exception) {
                    resolver.delete(uri, null, null)
                    Result.failure(e)
                }
            } else {
                val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                    ?: context.filesDir
                val targetDir = File(baseDir, "WeDo").apply { mkdirs() }
                val file = File(targetDir, fileName)
                FileOutputStream(file).use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        return Result.failure(IllegalStateException("图片编码失败"))
                    }
                }
                Result.success(file.absolutePath)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
