package fr.jnda.android.flashalert.tools

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class TemplateProviderTest {

    @Test
    fun testArrayToStringAndStringToArray() {
        val originalArray = arrayOf(100L, 200L, 100L, 400L)
        val stringRepresentation = TemplateProvider.arrayToString(originalArray)
        
        assertEquals("100,200,100,400", stringRepresentation)

        val parsedArray = TemplateProvider.stringToArray(stringRepresentation, arrayOf(50L))
        assertArrayEquals(originalArray, parsedArray)
    }

    @Test
    fun testInvalidStringToArrayFallback() {
        val defaultFallback = arrayOf(300L, 300L)
        val invalidString = "100,abc,200"

        val parsedArray = TemplateProvider.stringToArray(invalidString, defaultFallback)
        assertArrayEquals(defaultFallback, parsedArray)
    }

    @Test
    fun testTrimWhitespaceInStringToArray() {
        val stringWithSpaces = " 150 , 250 , 350 "
        val expected = arrayOf(150L, 250L, 350L)

        val parsedArray = TemplateProvider.stringToArray(stringWithSpaces, arrayOf())
        assertArrayEquals(expected, parsedArray)
    }
}
