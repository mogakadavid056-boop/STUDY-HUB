package com.example.data.documents

import com.example.data.config.AiConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DocumentImportManagerTest {

    @Test
    fun extractsDocxParagraphsAndLineBreaksFromZipArchive() {
        val wordXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:r><w:t>AGEG 201 Fluvial Geomorphology</w:t></w:r></w:p>
                <w:p><w:r><w:t>Hydraulic action, abrasion, and attrition.</w:t></w:r></w:p>
              </w:body>
            </w:document>
        """.trimIndent()

        val zipBytes = ByteArrayOutputStream().use { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("word/document.xml"))
                zip.write(wordXml.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            out.toByteArray()
        }

        val extracted = DocumentImportManager.extractTextFromDocxStream(ByteArrayInputStream(zipBytes))
        assertTrue(extracted.contains("AGEG 201 Fluvial Geomorphology"))
        assertTrue(extracted.contains("Hydraulic action, abrasion, and attrition."))
    }

    @Test
    fun extractsPptxSlidesInNumericSlideOrder() {
        val slide1 = """
            <p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
              <p:cSld><p:spTree><p:sp><p:txBody><a:p><a:r><a:t>Intro Coastal Systems</a:t></a:r></a:p></p:txBody></p:sp></p:spTree></p:cSld>
            </p:sld>
        """.trimIndent()
        val slide2 = """
            <p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
              <p:cSld><p:spTree><p:sp><p:txBody><a:p><a:r><a:t>Longshore Drift &amp; Mangroves</a:t></a:r></a:p></p:txBody></p:sp></p:spTree></p:cSld>
            </p:sld>
        """.trimIndent()

        val zipBytes = ByteArrayOutputStream().use { out ->
            ZipOutputStream(out).use { zip ->
                // Add slide2 before slide1 to ensure numeric sorting works regardless of zip entry order
                zip.putNextEntry(ZipEntry("ppt/slides/slide2.xml"))
                zip.write(slide2.toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                zip.putNextEntry(ZipEntry("ppt/slides/slide1.xml"))
                zip.write(slide1.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            out.toByteArray()
        }

        val slides = DocumentImportManager.extractSlidesFromPptxStream(ByteArrayInputStream(zipBytes))
        assertEquals(2, slides.size)
        assertTrue(slides[0].contains("Intro Coastal Systems"))
        assertTrue(slides[1].contains("Longshore Drift & Mangroves"))
    }

    @Test
    fun textImportProducesDeterministicSha256AndMultiPageChunks() = runBlocking {
        val longBody = "East African Rift Valley tectonics and volcanism. ".repeat(60)
        val bundle1 = DocumentImportManager.importTextDocument(
            unitId = 42L,
            topicId = null,
            title = "Rift Valley Tectonics",
            rawText = longBody,
            documentType = "LECTURE_NOTES",
            sourceAuthority = AiConfig.SourceAuthority.LECTURER_OFFICIAL,
            lecturerOrAuthor = "Dr. Mwangi"
        )
        val bundle2 = DocumentImportManager.importTextDocument(
            unitId = 42L,
            topicId = null,
            title = "Different Title Same Content",
            rawText = longBody,
            documentType = "LECTURE_NOTES"
        )
        val bundleDiff = DocumentImportManager.importTextDocument(
            unitId = 42L,
            topicId = null,
            title = "Other",
            rawText = "$longBody Extra line",
            documentType = "LECTURE_NOTES"
        )

        assertTrue(bundle1.pages.size >= 2)
        assertEquals(bundle1.pages.size, bundle1.document.pageCount)
        assertEquals(bundle1.document.contentHash, bundle2.document.contentHash)
        assertNotEquals(bundle1.document.contentHash, bundleDiff.document.contentHash)
    }
}
