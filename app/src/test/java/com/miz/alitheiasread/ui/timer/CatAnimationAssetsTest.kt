package com.miz.alitheiasread.ui.timer

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The idle pose is the reading animation with the book and arm layers removed, so a
 * re-import of the source asset must not silently bring them back.
 */
class CatAnimationAssetsTest {

    private val rawDir = listOf(File("src/main/res/raw"), File("app/src/main/res/raw"))
        .firstOrNull { it.isDirectory } ?: error("res/raw not found from ${File(".").absolutePath}")

    private fun animation(name: String): JsonObject =
        Json.parseToJsonElement(File(rawDir, name).readText()).jsonObject

    private fun layers(animation: JsonObject): List<JsonObject> =
        animation.getValue("layers").jsonArray.map { it.jsonObject }

    private fun JsonObject.name(): String = getValue("nm").jsonPrimitive.content

    @Test
    fun idlePoseHasNoBookOrArm() {
        val readingNames = layers(animation("reading_cat.json")).map { it.name() }
        val idleNames = layers(animation("idle_cat.json")).map { it.name() }

        for (layer in listOf("Libro Outlines", "BRAZO Outlines")) {
            assertTrue("$layer missing from the reading pose", layer in readingNames)
            assertTrue("$layer still drawn in the idle pose", layer !in idleNames)
        }
    }

    @Test
    fun idlePoseIsValidAndSameCanvas() {
        val reading = animation("reading_cat.json")
        val idle = animation("idle_cat.json")

        assertEquals(reading.getValue("w"), idle.getValue("w"))
        assertEquals(reading.getValue("h"), idle.getValue("h"))

        val ids = layers(idle).map { it.getValue("ind").jsonPrimitive.int }.toSet()
        for (layer in layers(idle)) {
            val parent = layer["parent"]?.jsonPrimitive?.int
            if (parent != null) {
                assertTrue("${layer.name()} keeps a dangling parent $parent", parent in ids)
            }
        }

        val first = idle.getValue("ip").jsonPrimitive.content.toDouble()
        val last = idle.getValue("op").jsonPrimitive.content.toDouble()
        assertTrue("idle pose has an empty frame range", last > first)
    }
}
