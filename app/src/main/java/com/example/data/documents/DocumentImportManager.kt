package com.example.data.documents

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.example.data.academic.DocumentPageEntity
import com.example.data.academic.StudyDocumentEntity
import com.example.data.config.AiConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ImportedDocumentBundle(
    val document: StudyDocumentEntity,
    val pages: List<DocumentPageEntity>
)

/**
 * Handles importing official PDFs, lecture slides, scanned note photos, and plain-text course
 * outlines into internal storage and extracting per-page assets for offline reading and OCR.
 */
object DocumentImportManager {

    fun resolveDisplayName(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            } ?: "Document_${System.currentTimeMillis()}"
        } catch (_: Exception) {
            "Document_${System.currentTimeMillis()}"
        }
    }

    suspend fun importPdfDocument(
        context: Context,
        unitId: Long,
        topicId: Long?,
        uri: Uri,
        title: String,
        documentType: String,
        sourceAuthority: String,
        lecturerOrAuthor: String
    ): ImportedDocumentBundle? = withContext(Dispatchers.IO) {
        val docsDir = File(context.filesDir, "academic_docs").apply { mkdirs() }
        val pagesDir = File(context.filesDir, "academic_pages").apply { mkdirs() }
        val pdfFile = File(docsDir, "doc_${UUID.randomUUID()}.pdf")

        try {
            val input = context.contentResolver.openInputStream(uri) ?: return@withContext null
            input.use { src ->
                FileOutputStream(pdfFile).use { dst -> src.copyTo(dst) }
            }

            val renderedPages = mutableListOf<DocumentPageEntity>()
            val now = System.currentTimeMillis()
            val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            pfd.use { descriptor ->
                val renderer = PdfRenderer(descriptor)
                renderer.use { pdf ->
                    val maxPagesToRender = pdf.pageCount.coerceAtMost(80)
                    for (index in 0 until maxPagesToRender) {
                        pdf.openPage(index).use { pdfPage ->
                            val scale = 2
                            val width = (pdfPage.width * scale).coerceIn(480, 1600)
                            val height = (pdfPage.height * scale).coerceIn(640, 2200)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bitmap)
                            canvas.drawColor(Color.WHITE)
                            pdfPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val pageFile = File(pagesDir, "pdf_${pdfFile.nameWithoutExtension}_p${index + 1}.jpg")
                            FileOutputStream(pageFile).use { out ->
                                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                            }
                            bitmap.recycle()

                            renderedPages.add(
                                DocumentPageEntity(
                                    documentId = 0L,
                                    pageNumber = index + 1,
                                    title = "Page ${index + 1}",
                                    imagePath = pageFile.absolutePath,
                                    updatedAt = now
                                )
                            )
                        }
                    }
                }
            }

            val cleanTitle = title.trim().ifBlank {
                resolveDisplayName(context, uri).substringBeforeLast(".")
            }
            val document = StudyDocumentEntity(
                unitId = unitId,
                topicId = topicId,
                title = cleanTitle,
                documentType = documentType,
                sourceAuthority = sourceAuthority,
                lecturerOrAuthor = lecturerOrAuthor.trim(),
                filePath = pdfFile.absolutePath,
                mimeType = "application/pdf",
                fileSizeBytes = pdfFile.length(),
                pageCount = renderedPages.size.coerceAtLeast(1),
                ocrStatus = "NONE",
                isAvailableOffline = true,
                lastOpenedPage = 1,
                createdAt = now,
                updatedAt = now
            )
            ImportedDocumentBundle(document = document, pages = renderedPages)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun importScannedImagePages(
        context: Context,
        unitId: Long,
        topicId: Long?,
        uris: List<Uri>,
        title: String,
        documentType: String,
        sourceAuthority: String,
        lecturerOrAuthor: String
    ): ImportedDocumentBundle? = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext null
        val pagesDir = File(context.filesDir, "academic_pages").apply { mkdirs() }
        val now = System.currentTimeMillis()
        val sortedUris = uris.sortedBy { resolveDisplayName(context, it) }
        val pageEntities = mutableListOf<DocumentPageEntity>()

        sortedUris.forEachIndexed { idx, uri ->
            val target = File(pagesDir, "scan_${UUID.randomUUID()}.jpg")
            val copied = try {
                context.contentResolver.openInputStream(uri)?.use { src ->
                    FileOutputStream(target).use { dst -> src.copyTo(dst) }
                    true
                } ?: false
            } catch (_: Exception) {
                false
            }
            if (copied) {
                val rawName = resolveDisplayName(context, uri).substringBeforeLast(".")
                pageEntities.add(
                    DocumentPageEntity(
                        documentId = 0L,
                        pageNumber = idx + 1,
                        title = rawName.ifBlank { "Page ${idx + 1}" },
                        imagePath = target.absolutePath,
                        updatedAt = now
                    )
                )
            }
        }

        if (pageEntities.isEmpty()) return@withContext null

        val document = StudyDocumentEntity(
            unitId = unitId,
            topicId = topicId,
            title = title.trim().ifBlank { "Scanned Notes (${pageEntities.size} pages)" },
            documentType = documentType,
            sourceAuthority = sourceAuthority,
            lecturerOrAuthor = lecturerOrAuthor.trim(),
            filePath = pageEntities.first().imagePath,
            mimeType = "image/*",
            fileSizeBytes = pageEntities.sumOf { File(it.imagePath ?: "").length() },
            pageCount = pageEntities.size,
            ocrStatus = "NONE",
            isAvailableOffline = true,
            lastOpenedPage = 1,
            createdAt = now,
            updatedAt = now
        )
        ImportedDocumentBundle(document = document, pages = pageEntities)
    }

    suspend fun importTextDocument(
        unitId: Long,
        topicId: Long?,
        title: String,
        rawText: String,
        documentType: String,
        sourceAuthority: String = AiConfig.SourceAuthority.LECTURER_OFFICIAL,
        lecturerOrAuthor: String = ""
    ): ImportedDocumentBundle {
        val now = System.currentTimeMillis()
        val cleanText = rawText.trim()
        val chunks = cleanText
            .chunked(1800)
            .ifEmpty { listOf("") }
        val pages = chunks.mapIndexed { idx, chunk ->
            DocumentPageEntity(
                documentId = 0L,
                pageNumber = idx + 1,
                title = "Section ${idx + 1}",
                extractedText = chunk,
                ocrConfidence = 1.0f,
                updatedAt = now
            )
        }
        val document = StudyDocumentEntity(
            unitId = unitId,
            topicId = topicId,
            title = title.trim().ifBlank { "Course Notes" },
            documentType = documentType,
            sourceAuthority = sourceAuthority,
            lecturerOrAuthor = lecturerOrAuthor.trim(),
            mimeType = "text/plain",
            fileSizeBytes = cleanText.toByteArray().size.toLong(),
            pageCount = pages.size,
            extractedFullText = cleanText,
            ocrStatus = "COMPLETED",
            isAvailableOffline = true,
            lastOpenedPage = 1,
            createdAt = now,
            updatedAt = now
        )
        return ImportedDocumentBundle(document = document, pages = pages)
    }
}
