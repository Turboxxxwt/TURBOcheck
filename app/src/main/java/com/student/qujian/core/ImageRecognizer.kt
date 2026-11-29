package com.student.qujian.core

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * 图片文字识别：从相册选取的取件码/短信截图中提取文字。
 *
 * 使用 ML Kit 中文识别模型，模型已内置于 AAR，全程本地完成，
 * 无需联网、不依赖 Google Play 服务下载模型，国内设备可直接使用。
 */
object ImageRecognizer {

    /** 中文 + 拉丁字符识别器（单例复用，避免每次重建） */
    private val recognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    /**
     * 识别图片中的文字。
     * @return 识别出的完整文本；无文字返回空字符串
     */
    suspend fun recognize(context: Context, uri: Uri): String = suspendCancellableCoroutine { cont ->
        val image = try {
            InputImage.fromFilePath(context, uri)
        } catch (e: Exception) {
            cont.resume("")
            return@suspendCancellableCoroutine
        }
        recognizer.process(image)
            .addOnSuccessListener { visionText -> cont.resume(visionText.text) }
            .addOnFailureListener { cont.resume("") }
            .addOnCanceledListener { cont.resume("") }
    }

    /**
     * 识别图片并直接解析出所有取件码。
     * @return 解析结果列表（已按码去重），识别失败或无取件码时返回空列表
     */
    suspend fun recognizePickups(context: Context, uri: Uri): List<CodeParser.Result> {
        val text = recognize(context, uri)
        return CodeParser.parseAll(text)
    }
}
