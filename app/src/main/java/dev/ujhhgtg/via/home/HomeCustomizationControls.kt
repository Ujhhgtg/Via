package dev.ujhhgtg.via.home

internal object HomeCustomizationControls {
    data class PaletteEntry(val color: Int, val title: String)
    val PALETTE = listOf(
        PaletteEntry(0, ""), PaletteEntry(0, ""), PaletteEntry(-13928247, "Classic blue"), PaletteEntry(-13287859, "Indigo"),
        PaletteEntry(-7707309, "Leather"), PaletteEntry(-4162752, "Walnut"), PaletteEntry(-1919870, "Birch"),
        PaletteEntry(-11776948, "Limestone"), PaletteEntry(-3848376, "Red"), PaletteEntry(-482746, "Orange"),
        PaletteEntry(-79799, "Yellow"), PaletteEntry(-4931980, "Green"), PaletteEntry(-9780028, "Cyan"),
        PaletteEntry(-10391622, "Blue"), PaletteEntry(-6592854, "Purple"), PaletteEntry(-3432857, "Brown"),
        PaletteEntry(-6578261, "Light grey"), PaletteEntry(-9876171, "Maroon"), PaletteEntry(-6801101, "Light Pink"),
        PaletteEntry(-2519416, "Carnation"), PaletteEntry(-2121393, "Hay"), PaletteEntry(-10790341, "Tawny"),
        PaletteEntry(-4480632, "Light brown"), PaletteEntry(-10727322, "Deep purple"),
    )
}
