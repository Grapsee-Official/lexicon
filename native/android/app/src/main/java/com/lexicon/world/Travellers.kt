package com.lexicon.world

/** Persistent portrait IDs are independent of the order in the fitting room. */
internal enum class Cut { BOB, THICKET, BRAID, PART, TOPKNOT, CURLS, MANE, CROP, PLAIT, WAVE }
internal enum class Detail { STUD, SCAR, SPECTACLES, BEARD, FEATHER, FRECKLES, DIADEM, RIBBON, HOOP, MOUSTACHE }
internal data class Likeness(
    val id: String, val cut: Cut, val detail: Detail,
    val skin: Int, val hair: Int, val iris: Int, val squareJaw: Boolean,
) {
    val title get() = id.replaceFirstChar { it.uppercase() }
}

internal object Travellers {
    const val DEFAULT = "sorrel"
    val cloaks = listOf(0x285C50, 0xA53D30, 0x3E4777)
    val all = listOf(
        Likeness(DEFAULT, Cut.BOB, Detail.FRECKLES, 0xF5C298, 0x98462D, 0x437654, false),
        Likeness("ash", Cut.THICKET, Detail.SCAR, 0xC88764, 0x292638, 0xBD7428, true),
        Likeness("lark", Cut.BRAID, Detail.RIBBON, 0x93573E, 0x372331, 0x72918B, false),
        Likeness("flint", Cut.PART, Detail.BEARD, 0xE0A57A, 0x563631, 0x627C93, true),
        Likeness("reed", Cut.TOPKNOT, Detail.HOOP, 0xDE9B69, 0x252638, 0x6E4231, true),
        Likeness("clover", Cut.CURLS, Detail.SPECTACLES, 0x7F4838, 0x271D24, 0xAF6D28, false),
        Likeness("frost", Cut.MANE, Detail.DIADEM, 0xF8D7BB, 0xD6D7DD, 0x58799C, false),
        Likeness("copper", Cut.CROP, Detail.STUD, 0xA36343, 0xB96637, 0x577C68, true),
        Likeness("rue", Cut.PLAIT, Detail.FEATHER, 0xE6AC82, 0x3D344C, 0x875B87, false),
        Likeness("wren", Cut.WAVE, Detail.FRECKLES, 0xF8CDB0, 0xD69B50, 0x56827F, true),
        Likeness("nightjar", Cut.BOB, Detail.HOOP, 0xB47351, 0x263453, 0xAB722C, true),
        Likeness("fern", Cut.THICKET, Detail.FEATHER, 0xECAC86, 0x392525, 0x637839, false),
        Likeness("hawk", Cut.BRAID, Detail.BEARD, 0xD29974, 0xBBBBB9, 0x396881, true),
        Likeness("willow", Cut.PART, Detail.SPECTACLES, 0xF4C196, 0x87373F, 0x486464, false),
        Likeness("iris", Cut.TOPKNOT, Detail.DIADEM, 0x95563E, 0x302331, 0x986D4E, false),
        Likeness("rowan", Cut.CURLS, Detail.MOUSTACHE, 0xC17D50, 0x4F302B, 0x63533B, true),
        Likeness("wolf", Cut.MANE, Detail.SCAR, 0xAB6C4E, 0x45313A, 0xA99251, true),
        Likeness("briar", Cut.CROP, Detail.HOOP, 0xF2B78F, 0xD4AF7C, 0x477C89, false),
        Likeness("alder", Cut.PLAIT, Detail.MOUSTACHE, 0x844733, 0x242022, 0xA47044, true),
        Likeness("marigold", Cut.WAVE, Detail.RIBBON, 0xE6B294, 0x583225, 0x66824A, false)
    )
    private val byId = all.associateBy { it.id }
    operator fun contains(id: String) = id in byId
    operator fun get(id: String) = byId.getValue(id)
}
