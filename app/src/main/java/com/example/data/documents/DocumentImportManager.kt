package com.example.data.documents

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.example.data.academic.DocumentPageEntity
import com.example.data.academic.StudyDocumentEntity
import com.example.data.config.AiConfig
import com.example.data.diagnostics.CrashDiagnostics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.StringReader
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipInputStream

data class ImportedDocumentBundle(
    val document: StudyDocumentEntity,
    val pages: List<DocumentPageEntity>
)

sealed class DocumentImportOutcome {
    data class Success(
        val bundle: ImportedDocumentBundle,
        val fileName: String
    ) : DocumentImportOutcome()

    data class Failed(
        val fileName: String,
        val reason: String
    ) : DocumentImportOutcome()
}

/**
 * Handles importing PDF, DOCX, PPTX, TXT/MD, scanned images, and pasted outlines into internal
 * offline storage with SHA-256 duplicate hashing, memory-safe PDF/image compression, and pure
 * Kotlin XML parsing for Office documents.
 */
object DocumentImportManager {

    private const val MAX_RENDER_WIDTH_PX = 1240
    private const val MAX_SCAN_DIM_PX = 1400
    private const val MAX_PDF_PREFETCH_PAGES = 80

    fun resolveDisplayName(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Document_${System.currentTimeMillis()}"
        } catch (_: Exception) {
            "Document_${System.currentTimeMillis()}"
        }
    }

    fun computeSha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(8192)
            var read = input.read(buf)
            while (read >= 0) {
                if (read > 0) digest.update(buf, 0, read)
                read = input.read(buf)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun computeSha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(bytes).joinToString("") { "%02x".format(it) }
    }

    /**
     * Automatically routes a picked file URI (PDF, DOCX, PPTX, TXT/MD, or image) into the right
     * background extractor and returns a structured result with clear error details on failure.
     */
    suspend fun importAnyDocumentUri(
        context: Context,
        unitId: Long,
        topicId: Long?,
        uri: Uri,
        title: String,
        documentType: String,
        sourceAuthority: String,
        lecturerOrAuthor: String
    ): DocumentImportOutcome = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(context, uri)
        val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        val ext = displayName.substringAfterLast('.', "").lowercase()

        when {
            mime == "application/pdf" || ext == "pdf" -> {
                importPdfDocumentOutcome(context, unitId, topicId, uri, displayName, title, documentType, sourceAuthority, lecturerOrAuthor)
            }
            ext == "docx" || mime.contains("wordprocessingml") -> {
                importDocxDocumentOutcome(context, unitId, topicId, uri, displayName, title, documentType, sourceAuthority, lecturerOrAuthor)
            }
            ext == "pptx" || mime.contains("presentationml") -> {
                importPptxDocumentOutcome(context, unitId, topicId, uri, displayName, title, documentType, sourceAuthority, lecturerOrAuthor)
            }
            mime.startsWith("image/") || ext in listOf("jpg", "jpeg", "png", "webp") -> {
                val bundle = importScannedImagePages(context, unitId, topicId, listOf(uri), title.ifBlank { displayName.substringBeforeLast('.') }, documentType, sourceAuthority, lecturerOrAuthor)
                if (bundle != null) DocumentImportOutcome.Success(bundle, displayName)
                else DocumentImportOutcome.Failed(displayName, "Could not decode or save the selected image.")
            }
            mime.startsWith("text/") || ext in listOf("txt", "md", "csv", "notes") -> {
                importTextUriOutcome(context, unitId, topicId, uri, displayName, title, documentType, sourceAuthority, lecturerOrAuthor)
            }
            else -> {
                // Fallback: try reading UTF-8 text or fail cleanly
                val fallbackText = try {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                } catch (_: Exception) {
                    null
                }
                if (!fallbackText.isNullOrBlank() && fallbackText.none { it.code in 1..8 }) {
                    val bundle = importTextDocument(
                        unitId = unitId,
                        topicId = topicId,
                        title = title.ifBlank { displayName.substringBeforeLast('.') },
                        rawText = fallbackText,
                        documentType = documentType,
                        sourceAuthority = sourceAuthority,
                        lecturerOrAuthor = lecturerOrAuthor
                    )
                    DocumentImportOutcome.Success(bundle, displayName)
                } else {
                    DocumentImportOutcome.Failed(
                        displayName,
                        "Unsupported file format (${ext.ifBlank { mime.ifBlank { "unknown" } }}). Supported: PDF, DOCX, PPTX, TXT, Images."
                    )
                }
            }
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
    ): ImportedDocumentBundle? {
        val displayName = resolveDisplayName(context, uri)
        return when (val res = importPdfDocumentOutcome(context, unitId, topicId, uri, displayName, title, documentType, sourceAuthority, lecturerOrAuthor)) {
            is DocumentImportOutcome.Success -> res.bundle
            is DocumentImportOutcome.Failed -> null
        }
    }

    private suspend fun importPdfDocumentOutcome(
        context: Context,
        unitId: Long,
        topicId: Long?,
        uri: Uri,
        displayName: String,
        title: String,
        documentType: String,
        sourceAuthority: String,
        lecturerOrAuthor: String
    ): DocumentImportOutcome = withContext(Dispatchers.IO) {
        val docsDir = File(context.filesDir, "academic_docs").apply { mkdirs() }
        val pagesDir = File(context.filesDir, "academic_pages").apply { mkdirs() }
        val pdfFile = File(docsDir, "doc_${UUID.randomUUID()}.pdf")

        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: return@withContext DocumentImportOutcome.Failed(displayName, "Cannot open PDF stream from storage.")
            input.use { src ->
                FileOutputStream(pdfFile).use { dst -> src.copyTo(dst) }
            }
            if (pdfFile.length() == 0L) {
                pdfFile.delete()
                return@withContext DocumentImportOutcome.Failed(displayName, "Selected PDF file is empty (0 bytes).")
            }

            val hash = computeSha256Hex(pdfFile)
            val renderedPages = mutableListOf<DocumentPageEntity>()
            val now = System.currentTimeMillis()
            var totalPdfPages = 1

            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { pdf ->
                    totalPdfPages = pdf.pageCount.coerceAtLeast(1)
                    val maxPagesToRender = totalPdfPages.coerceAtMost(MAX_PDF_PREFETCH_PAGES)
                    for (index in 0 until maxPagesToRender) {
                        pdf.openPage(index).use { pdfPage ->
                            val aspect = if (pdfPage.width > 0) pdfPage.height.toFloat() / pdfPage.width.toFloat() else 1.414f
                            val targetWidth = (pdfPage.width * 2).coerceIn(480, MAX_RENDER_WIDTH_PX)
                            val targetHeight = (targetWidth * aspect).toInt().coerceIn(500, 1900)
                            val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.RGB_565)
                            try {
                                val canvas = Canvas(bitmap)
                                canvas.drawColor(Color.WHITE)
                                pdfPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                val pageFile = File(pagesDir, "pdf_${pdfFile.nameWithoutExtension}_p${index + 1}.jpg")
                                FileOutputStream(pageFile).use { out ->
                                    bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
                                }

                                renderedPages.add(
                                    DocumentPageEntity(
                                        documentId = 0L,
                                        pageNumber = index + 1,
                                        title = "Page ${index + 1}",
                                        imagePath = pageFile.absolutePath,
                                        updatedAt = now
                                    )
                                )
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                }
            }

            val cleanTitle = title.trim().ifBlank { displayName.substringBeforeLast(".") }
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
                pageCount = totalPdfPages,
                ocrStatus = "NONE",
                isAvailableOffline = true,
                lastOpenedPage = 1,
                createdAt = now,
                updatedAt = now,
                contentHash = hash,
                importStatus = "COMPLETED"
            )
            DocumentImportOutcome.Success(ImportedDocumentBundle(document = document, pages = renderedPages), displayName)
        } catch (e: Exception) {
            pdfFile.delete()
            CrashDiagnostics.record("DOCUMENT_IMPORT", "PDF import failed for $displayName", severity = "ERROR", throwable = e)
            DocumentImportOutcome.Failed(displayName, "PDF rendering failed: ${e.localizedMessage ?: "corrupted or password-protected PDF"}")
        }
    }

    private suspend fun importDocxDocumentOutcome(
        context: Context,
        unitId: Long,
        topicId: Long?,
        uri: Uri,
        displayName: String,
        title: String,
        documentType: String,
        sourceAuthority: String,
        lecturerOrAuthor: String
    ): DocumentImportOutcome = withContext(Dispatchers.IO) {
        val docsDir = File(context.filesDir, "academic_docs").apply { mkdirs() }
        val docxFile = File(docsDir, "doc_${UUID.randomUUID()}.docx")
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: return@withContext DocumentImportOutcome.Failed(displayName, "Cannot open DOCX file.")
            input.use { src -> FileOutputStream(docxFile).use { dst -> src.copyTo(dst) } }

            val hash = computeSha256Hex(docxFile)
            val extractedText = FileInputStream(docxFile).use { extractTextFromDocxStream(it) }
            if (extractedText.isBlank()) {
                docxFile.delete()
                return@withContext DocumentImportOutcome.Failed(displayName, "No readable text found inside DOCX archive.")
            }

            val now = System.currentTimeMillis()
            val cleanTitle = title.trim().ifBlank { displayName.substringBeforeLast(".") }
            val chunks = extractedText.chunked(1800).ifEmpty { listOf(extractedText) }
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
                title = cleanTitle,
                documentType = documentType,
                sourceAuthority = sourceAuthority,
                lecturerOrAuthor = lecturerOrAuthor.trim(),
                filePath = docxFile.absolutePath,
                mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                fileSizeBytes = docxFile.length(),
                pageCount = pages.size,
                extractedFullText = extractedText,
                ocrStatus = "COMPLETED",
                isAvailableOffline = true,
                lastOpenedPage = 1,
                createdAt = now,
                updatedAt = now,
                contentHash = hash,
                importStatus = "COMPLETED"
            )
            DocumentImportOutcome.Success(ImportedDocumentBundle(document, pages), displayName)
        } catch (e: Exception) {
            docxFile.delete()
            CrashDiagnostics.record("DOCUMENT_IMPORT", "DOCX import failed for $displayName", severity = "ERROR", throwable = e)
            DocumentImportOutcome.Failed(displayName, "DOCX extraction failed: ${e.localizedMessage ?: "invalid archive"}")
        }
    }

    private suspend fun importPptxDocumentOutcome(
        context: Context,
        unitId: Long,
        topicId: Long?,
        uri: Uri,
        displayName: String,
        title: String,
        documentType: String,
        sourceAuthority: String,
        lecturerOrAuthor: String
    ): DocumentImportOutcome = withContext(Dispatchers.IO) {
        val docsDir = File(context.filesDir, "academic_docs").apply { mkdirs() }
        val pptxFile = File(docsDir, "doc_${UUID.randomUUID()}.pptx")
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: return@withContext DocumentImportOutcome.Failed(displayName, "Cannot open PPTX file.")
            input.use { src -> FileOutputStream(pptxFile).use { dst -> src.copyTo(dst) } }

            val hash = computeSha256Hex(pptxFile)
            val slides = FileInputStream(pptxFile).use { extractSlidesFromPptxStream(it) }
            if (slides.isEmpty()) {
                pptxFile.delete()
                return@withContext DocumentImportOutcome.Failed(displayName, "No readable slide text found inside PPTX archive.")
            }

            val now = System.currentTimeMillis()
            val cleanTitle = title.trim().ifBlank { displayName.substringBeforeLast(".") }
            val pages = slides.mapIndexed { idx, slideText ->
                DocumentPageEntity(
                    documentId = 0L,
                    pageNumber = idx + 1,
                    title = "Slide ${idx + 1}",
                    extractedText = slideText,
                    ocrConfidence = 1.0f,
                    updatedAt = now
                )
            }
            val fullText = slides.mapIndexed { idx, s -> "--- Slide ${idx + 1} ---\n$s" }.joinToString("\n\n")
            val document = StudyDocumentEntity(
                unitId = unitId,
                topicId = topicId,
                title = cleanTitle,
                documentType = if (documentType == "LECTURE_NOTES") "LECTURE_SLIDES" else documentType,
                sourceAuthority = sourceAuthority,
                lecturerOrAuthor = lecturerOrAuthor.trim(),
                filePath = pptxFile.absolutePath,
                mimeType = "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                fileSizeBytes = pptxFile.length(),
                pageCount = pages.size,
                extractedFullText = fullText,
                ocrStatus = "COMPLETED",
                isAvailableOffline = true,
                lastOpenedPage = 1,
                createdAt = now,
                updatedAt = now,
                contentHash = hash,
                importStatus = "COMPLETED"
            )
            DocumentImportOutcome.Success(ImportedDocumentBundle(document, pages), displayName)
        } catch (e: Exception) {
            pptxFile.delete()
            CrashDiagnostics.record("DOCUMENT_IMPORT", "PPTX import failed for $displayName", severity = "ERROR", throwable = e)
            DocumentImportOutcome.Failed(displayName, "PPTX extraction failed: ${e.localizedMessage ?: "invalid presentation"}")
        }
    }

    private suspend fun importTextUriOutcome(
        context: Context,
        unitId: Long,
        topicId: Long?,
        uri: Uri,
        displayName: String,
        title: String,
        documentType: String,
        sourceAuthority: String,
        lecturerOrAuthor: String
    ): DocumentImportOutcome = withContext(Dispatchers.IO) {
        try {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: return@withContext DocumentImportOutcome.Failed(displayName, "Cannot read text file.")
            if (raw.isBlank()) {
                return@withContext DocumentImportOutcome.Failed(displayName, "Selected text file is empty.")
            }
            val bundle = importTextDocument(
                unitId = unitId,
                topicId = topicId,
                title = title.trim().ifBlank { displayName.substringBeforeLast('.') },
                rawText = raw,
                documentType = documentType,
                sourceAuthority = sourceAuthority,
                lecturerOrAuthor = lecturerOrAuthor
            )
            DocumentImportOutcome.Success(bundle, displayName)
        } catch (e: Exception) {
            CrashDiagnostics.record("DOCUMENT_IMPORT", "TXT import failed for $displayName", severity = "ERROR", throwable = e)
            DocumentImportOutcome.Failed(displayName, "Could not read text file: ${e.localizedMessage}")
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
        val combinedDigest = MessageDigest.getInstance("SHA-256")

        sortedUris.forEachIndexed { idx, uri ->
            val target = File(pagesDir, "scan_${UUID.randomUUID()}.jpg")
            val saved = saveCompressedScanImage(context, uri, target)
            if (saved) {
                combinedDigest.update(FileInputStream(target).use { it.readBytes() })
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

        val hashHex = combinedDigest.digest().joinToString("") { "%02x".format(it) }
        val document = StudyDocumentEntity(
            unitId = unitId,
            topicId = topicId,
            title = title.trim().ifBlank { "Scanned Notes (${pageEntities.size} pages)" },
            documentType = documentType,
            sourceAuthority = sourceAuthority,
            lecturerOrAuthor = lecturerOrAuthor.trim(),
            filePath = pageEntities.first().imagePath,
            mimeType = "image/jpeg",
            fileSizeBytes = pageEntities.sumOf { File(it.imagePath ?: "").length() },
            pageCount = pageEntities.size,
            ocrStatus = "NONE",
            isAvailableOffline = true,
            lastOpenedPage = 1,
            createdAt = now,
            updatedAt = now,
            contentHash = hashHex,
            importStatus = "COMPLETED"
        )
        ImportedDocumentBundle(document = document, pages = pageEntities)
    }

    private fun saveCompressedScanImage(context: Context, uri: Uri, targetFile: File): Boolean {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return false
            if (bytes.isEmpty()) return false

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                FileOutputStream(targetFile).use { it.write(bytes) }
                return true
            }

            var sampleSize = 1
            while (boundsOpts.outWidth / sampleSize > MAX_SCAN_DIM_PX || boundsOpts.outHeight / sampleSize > MAX_SCAN_DIM_PX) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                ?: run {
                    FileOutputStream(targetFile).use { it.write(bytes) }
                    return true
                }
            try {
                FileOutputStream(targetFile).use { out ->
                    decoded.compress(Bitmap.CompressFormat.JPEG, 82, out)
                }
            } finally {
                decoded.recycle()
            }
            true
        } catch (e: Exception) {
            CrashDiagnostics.record("DOCUMENT_IMPORT", "Scan image compression error", severity = "WARN", throwable = e)
            false
        }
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
        val hash = computeSha256Hex(cleanText.toByteArray(Charsets.UTF_8))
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
            updatedAt = now,
            contentHash = hash,
            importStatus = "COMPLETED"
        )
        return ImportedDocumentBundle(document = document, pages = pages)
    }

    /**
     * Pure Kotlin XML text extractor for DOCX (`word/document.xml`).
     */
    fun extractTextFromDocxStream(input: InputStream): String {
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.equals("word/document.xml", ignoreCase = true)) {
                    val xmlBytes = zip.readBytes()
                    return parseWordXmlText(xmlBytes.toString(Charsets.UTF_8))
                }
                entry = zip.nextEntry
            }
        }
        return ""
    }

    internal fun parseWordXmlText(xml: String): String {
        val sb = StringBuilder()
        val factory = XmlPullParserFactory.newInstance()
        factory.isNamespaceAware = false
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))
        var insideTextTag = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val local = parser.name.substringAfterLast(':')
                    if (local == "t") insideTextTag = true
                    else if (local == "br") sb.append('\n')
                    else if (local == "tab") sb.append('\t')
                }
                XmlPullParser.TEXT -> {
                    if (insideTextTag) sb.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> {
                    val local = parser.name.substringAfterLast(':')
                    if (local == "t") insideTextTag = false
                    else if (local == "p") sb.append('\n')
                }
            }
            event = parser.next()
        }
        return sb.toString().replace(Regex("\n{3,}"), "\n\n").trim()
    }

    /**
     * Pure Kotlin XML extractor for PPTX (`ppt/slides/slideN.xml`), sorted numerically by slide index.
     */
    fun extractSlidesFromPptxStream(input: InputStream): List<String> {
        val slidesMap = mutableMapOf<Int, String>()
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val match = Regex("ppt/slides/slide(\\d+)\\.xml", RegexOption.IGNORE_CASE).matchEntire(entry.name)
                if (!entry.isDirectory && match != null) {
                    val slideIndex = match.groupValues[1].toIntOrNull() ?: Int.MAX_VALUE
                    val xml = zip.readBytes().toString(Charsets.UTF_8)
                    val parsed = parsePresentationSlideXml(xml)
                    if (parsed.isNotBlank()) {
                        slidesMap[slideIndex] = parsed
                    }
                }
                entry = zip.nextEntry
            }
        }
        return slidesMap.entries.sortedBy { it.key }.map { it.value }
    }

    internal fun parsePresentationSlideXml(xml: String): String {
        val sb = StringBuilder()
        val factory = XmlPullParserFactory.newInstance()
        factory.isNamespaceAware = false
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))
        var insideText = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val local = parser.name.substringAfterLast(':')
                    if (local == "t") insideText = true
                }
                XmlPullParser.TEXT -> {
                    if (insideText) sb.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> {
                    val local = parser.name.substringAfterLast(':')
                    if (local == "t") insideText = false
                    else if (local == "p") sb.append('\n')
                }
            }
            event = parser.next()
        }
        return sb.toString().replace(Regex("\n{2,}"), "\n").trim()
    }
}
