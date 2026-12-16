package com.fischmacro.app

fun rgb(r: Int, g: Int, b: Int) = (r shl 16) or (g shl 8) or b

/**
 * A rod's reel bar is described by the colour of its TRACK (the long strip the bar slides on).
 * The player bar and the fish marker are found relative to that track.
 * Colours were estimated from each rod's preview picture, so a few may need a nudge:
 * edit [track] / [tol] for the rod, rebuild, and test (see Guidelines > Troubleshooting).
 * Each rod's preview image is res/drawable-nodpi/rod_<id>.png.
 */
data class RodProfile(
    val id: String, val name: String, val version: String, val updated: String,
    val track: Int, val tol: Int = 55,
)

object Rods {
    val all = listOf(
        RodProfile("default", "Default", "v54", "Dec 13, 2026 8:18 PM", rgb(35, 35, 38)),
        RodProfile("doomsekkar", "Doomsekkar", "v1", "Dec 9, 2026 11:52 AM", rgb(48, 30, 66)),
        RodProfile("astraeus_serenade", "Astraeus Serenade", "v6", "Dec 14, 2026 6:41 PM", rgb(27, 20, 36)),
        RodProfile("halibut_harpoon", "Halibut Harpoon", "v7", "Dec 14, 2026 8:27 AM", rgb(42, 38, 116)),
        RodProfile("halibut_harpoon_skin", "Halibut Harpoon (Skin)", "v2", "Dec 15, 2026 10:47 AM", rgb(150, 150, 155)),
        RodProfile("remembrance", "Remembrance", "v1", "Dec 15, 2026 4:33 PM", rgb(106, 109, 108)),
        RodProfile("duskwire", "Duskwire", "v6", "Dec 6, 2026 2:50 AM", rgb(2, 3, 5)),
        RodProfile("fabulous", "Fabulous", "v7", "Dec 15, 2026 6:35 PM", rgb(30, 27, 30)),
        RodProfile("pinion_s_aria", "Pinion's Aria", "v23", "Dec 13, 2026 12:51 AM", rgb(182, 179, 207)),
        RodProfile("pinion_s_aria_skin", "Pinion's Aria (Skin)", "v2", "Dec 13, 2026 12:51 AM", rgb(161, 48, 51)),
        RodProfile("oppressor", "Oppressor", "v13", "Dec 10, 2026 9:17 AM", rgb(77, 85, 89)),
        RodProfile("bellona_s_waraxe", "Bellona's Waraxe", "v4", "Dec 6, 2026 2:50 AM", rgb(35, 35, 38)),
        RodProfile("toxic_spire", "Toxic Spire", "v4", "Dec 3, 2026 4:24 PM", rgb(30, 30, 32)),
        RodProfile("soulseamed_felina", "Soulseamed Felina", "v7", "Dec 6, 2026 4:25 PM", rgb(85, 78, 81)),
        RodProfile("hammyshark", "Hammyshark", "v3", "Dec 6, 2026 2:31 AM", rgb(189, 235, 240)),
        RodProfile("migu_rod", "Migu Rod", "v8", "Dec 6, 2026 2:50 AM", rgb(217, 67, 81)),
        RodProfile("rainbow_cluster_rod", "Rainbow Cluster Rod", "v2", "Dec 6, 2026 2:31 AM", rgb(16, 16, 17)),
        RodProfile("black_fairy", "Black Fairy", "v17", "Dec 15, 2026 3:24 AM", rgb(18, 20, 18)),
        RodProfile("black_fairy_skin", "Black Fairy (Skin)", "v5", "Dec 15, 2026 3:24 AM", rgb(62, 64, 77)),
        RodProfile("chasm_stalker", "Chasm-Stalker", "v2", "Dec 14, 2026 6:41 PM", rgb(43, 30, 30)),
        RodProfile("onirifalx", "Onirifalx", "v4", "Dec 13, 2026 8:56 PM", rgb(13, 15, 18)),
        RodProfile("blade_of_glorp", "Blade of Glorp", "v4", "Dec 6, 2026 2:50 AM", rgb(24, 28, 26)),
        RodProfile("lullaby", "Lullaby", "v6", "", rgb(45, 40, 70)),
        RodProfile("masterline", "Masterline", "v2", "Dec 6, 2026 2:08 PM", rgb(21, 24, 20)),
        RodProfile("masterline_skin", "Masterline (Skin)", "v1", "Dec 16, 2026 5:12 AM", rgb(228, 100, 138)),
        RodProfile("random_rod", "Random Rod", "v2", "Dec 6, 2026 6:21 PM", rgb(81, 128, 153)),
        RodProfile("tryhard_rod", "Tryhard Rod", "v2", "Dec 14, 2026 6:41 PM", rgb(61, 42, 35)),
        RodProfile("tranquility", "Tranquility", "v19", "Dec 14, 2026 6:41 PM", rgb(34, 34, 35)),
        RodProfile("record_breaker", "Record Breaker", "v4", "Dec 8, 2026 10:39 AM", rgb(25, 22, 21)),
        RodProfile("luminescent_oath", "Luminescent Oath", "v1", "Dec 6, 2026 7:22 PM", rgb(12, 13, 27)),
        RodProfile("noiseform", "Noiseform", "v3", "Dec 12, 2026 9:09 AM", rgb(106, 152, 111)),
        RodProfile("xorcist", "Xorcist", "v3", "Dec 14, 2026 6:41 PM", rgb(14, 15, 14)),
        RodProfile("d_r_e_d", "D.R.E.D.", "v4", "Dec 14, 2026 6:41 PM", rgb(36, 37, 36)),
        RodProfile("nates_blade", "Nates Blade", "v2", "Dec 7, 2026 11:59 PM", rgb(38, 0, 0)),
        RodProfile("ruinous_oath_skin", "Ruinous Oath (Skin)", "v2", "Dec 14, 2026 6:41 PM", rgb(80, 24, 29)),
        RodProfile("ruinous_oath", "Ruinous Oath", "v1", "Dec 9, 2026 7:43 AM", rgb(25, 29, 26)),
        RodProfile("darkheart", "Darkheart", "v2", "Dec 14, 2026 6:41 PM", rgb(47, 47, 48)),
        RodProfile("verdant_oath", "Verdant Oath", "v1", "Dec 8, 2026 6:54 PM", rgb(31, 51, 20)),
        RodProfile("castbound", "Castbound", "v1", "Dec 9, 2026 5:06 AM", rgb(13, 15, 19)),
        RodProfile("tidemourner", "Tidemourner", "v2", "Dec 9, 2026 6:29 PM", rgb(35, 35, 38)),
        RodProfile("nico_s_yarncaster", "Nico's Yarncaster", "v2", "Dec 14, 2026 6:41 PM", rgb(200, 144, 154)),
        RodProfile("stellarwave_melody", "Stellarwave Melody", "v5", "Dec 14, 2026 8:54 AM", rgb(21, 9, 32)),
        RodProfile("polaris_serenade", "Polaris Serenade", "v4", "Dec 14, 2026 6:41 PM", rgb(110, 182, 162)),
        RodProfile("santa_s_wishkeeper", "Santa's Wishkeeper", "v3", "Dec 15, 2026 7:06 PM", rgb(2, 2, 2)),
        RodProfile("olympian_godbreaker", "Olympian Godbreaker", "v1", "Dec 14, 2026 3:01 PM", rgb(56, 28, 26)),
        RodProfile("bloomspire_blooming_splendor_skin", "Bloomspire: Blooming Splendor (Skin)", "v2", "Dec 15, 2026 5:15 AM", rgb(99, 105, 100)),
        RodProfile("abyssal_godseeker", "Abyssal Godseeker", "", "", rgb(142, 86, 31)),
        RodProfile("amouria", "Amouria", "", "", rgb(103, 64, 92)),
        RodProfile("angel_s_minigame", "Angel's Minigame", "", "", rgb(41, 40, 38)),
        RodProfile("antimatter", "AntiMatter", "", "", rgb(0, 0, 0)),
        RodProfile("apollo_s_sunshot", "Apollo's Sunshot", "", "", rgb(48, 37, 28)),
        RodProfile("axe_of_rhoads", "Axe of Rhoads", "", "", rgb(119, 122, 116)),
        RodProfile("bananade_serenade", "Bananade Serenade", "", "", rgb(0, 0, 0)),
        RodProfile("beach_ball_rod", "Beach Ball Rod", "", "", rgb(244, 170, 117)),
        RodProfile("berrynade_serenade", "Berrynade Serenade", "", "", rgb(248, 182, 200)),
        RodProfile("bitter_bass", "Bitter Bass", "", "", rgb(0, 0, 0)),
        RodProfile("blackout_crusher", "Blackout Crusher", "", "", rgb(26, 26, 26)),
        RodProfile("blueberry_serenade", "Blueberry Serenade", "", "", rgb(0, 0, 0)),
        RodProfile("cerebra", "Cerebra", "", "", rgb(208, 146, 185)),
        RodProfile("cheeto_rod", "Cheeto Rod", "", "", rgb(138, 68, 8)),
        RodProfile("chrysalis", "Chrysalis", "", "", rgb(13, 12, 17)),
        RodProfile("creamsicle_rod", "Creamsicle Rod", "", "", rgb(122, 179, 181)),
        RodProfile("crowbar", "Crowbar", "", "", rgb(36, 30, 47)),
        RodProfile("eardrum", "Eardrum", "", "", rgb(10, 10, 14)),
        RodProfile("experimental_rod", "Experimental Rod", "", "", rgb(4, 4, 4)),
        RodProfile("flimsy_rod", "Flimsy Rod", "", "", rgb(149, 141, 127)),
        RodProfile("lemonade_serenade", "Lemonade Serenade", "", "", rgb(157, 90, 30)),
        RodProfile("maelstrom", "Maelstrom", "", "", rgb(16, 15, 15)),
        RodProfile("nico", "Nico", "", "", rgb(178, 156, 164)),
        RodProfile("nilcaster", "NilCaster", "", "", rgb(0, 39, 0)),
        RodProfile("noctone", "Noctone", "", "", rgb(0, 0, 0)),
        RodProfile("pool_noodle_rod", "Pool Noodle Rod", "", "", rgb(49, 91, 142)),
        RodProfile("poseidon_s_lance", "Poseidon's Lance", "", "", rgb(3, 3, 3)),
        RodProfile("requiem", "Requiem", "", "", rgb(5, 5, 6)),
        RodProfile("sanguine_spire", "Sanguine Spire", "", "", rgb(6, 2, 3)),
        RodProfile("silly_fun_happy_rod", "Silly Fun Happy Rod", "", "", rgb(2, 3, 3)),
        RodProfile("snowman_rod", "Snowman Rod", "", "", rgb(70, 111, 151)),
        RodProfile("sword_of_darkness", "Sword of Darkness", "", "", rgb(6, 6, 6)),
        RodProfile("thalassar_s_ruin", "Thalassar's Ruin", "", "", rgb(2, 3, 3)),
        RodProfile("wingripper", "Wingripper", "", "", rgb(5, 6, 6)),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id } ?: all[0]
}
