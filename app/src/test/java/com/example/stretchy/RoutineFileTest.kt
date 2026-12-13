package com.example.stretchy

import com.example.stretchy.features.datatransport.RoutineFile
import org.junit.Assert.*
import org.junit.Test

class RoutineFileTest {
    @Test
    fun readsLegacyFieldsAndKeepsArrayOrder() {
        val json = """[{"id":42,"name":"Old routine","trainingType":"BODYWEIGHT","finished":true,
            "activities":[{"activityId":5,"activityOrder":3,"name":"Hold","activityType":"TIMELESS_EXERCISE","duration":5},
            {"activityOrder":1,"name":"","activityType":"BREAK","duration":10}]}]"""
        val routine = RoutineFile.read(json.reader()).single()
        assertEquals("Old routine", routine.name)
        assertEquals(listOf("Hold", ""), routine.activities.map { it.name })
        assertEquals(listOf(0, 10), routine.activities.map { it.duration })
    }

    @Test
    fun invalidLaterRoutineFailsTheEntireFile() {
        val json = """[{"name":"Draft","trainingType":"STRETCH","finished":false,"activities":[]},
            {"name":"Broken","trainingType":"STRETCH","finished":true,
            "activities":[{"name":"Step","activityType":"BREAK","duration":-1}]}]"""
        val error = assertThrows(IllegalArgumentException::class.java) { RoutineFile.read(json.reader()) }
        assertTrue(error.message.orEmpty().contains("Routine 2, step 1"))
    }
}
