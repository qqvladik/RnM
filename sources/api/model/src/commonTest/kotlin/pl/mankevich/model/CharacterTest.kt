package pl.mankevich.model

import kotlin.test.Test
import kotlin.test.assertEquals

class CharacterTest {

    @Test
    fun character_exposes_its_constructor_fields() {
        val rick = Character(
            id = 1,
            name = "Rick Sanchez",
            status = "Alive",
            species = "Human",
            type = "",
            gender = "Male",
            origin = LocationShort(id = 1, name = "Earth (C-137)"),
            location = LocationShort(id = 20, name = "Earth (Replacement Dimension)"),
            image = "https://rickandmortyapi.com/api/character/avatar/1.jpeg",
        )

        assertEquals("Rick Sanchez", rick.name)
        assertEquals(1, rick.origin.id)
        assertEquals(20, rick.location.id)
    }
}
