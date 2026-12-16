package com.fischmacro.app

fun rgb(r: Int, g: Int, b: Int) = (r shl 16) or (g shl 8) or b

/**
 * A rod's reel bar is described by the colour of its dark TRACK. The player bar and the fish marker
 * are found relative to that track, so only one colour per rod has to be right.
 * If a rod is not detected on your phone, nudge [track] / [tol] here (see Guidelines > Troubleshooting).
 */
data class RodProfile(val id: String, val name: String, val version: String, val track: Int, val tol: Int = 50)

object Rods {
    val all = listOf(
        RodProfile("doomsekkar", "Doomsekkar", "v1", rgb(80, 40, 130)),
        RodProfile("default", "Default", "v54", rgb(35, 35, 38)),
        RodProfile("astraeus", "Astraeus Serenade", "v6", rgb(55, 45, 110)),
        RodProfile("halibut", "Halibut Harpoon", "v7", rgb(60, 55, 150)),
        RodProfile("halibut_skin", "Halibut Harpoon (Skin)", "v2", rgb(165, 35, 45)),
        RodProfile("remembrance", "Remembrance", "v1", rgb(125, 125, 125)),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id } ?: all[1]
}
