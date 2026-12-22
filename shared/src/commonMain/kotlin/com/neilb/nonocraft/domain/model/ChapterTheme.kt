package com.neilb.nonocraft.domain.model

/**
 * The look of a campaign chapter (D§8): a name in both languages, an emoji and its own colour on the map.
 * The 100 chapters are the backend's plan (`src/features/seeding/chapters.ts`); change both together.
 */
class ChapterTheme private constructor(
    val id: String,
    private val title: String,
    private val titleTr: String,
    val icon: String,
    private val onDark: Long,
    private val onLight: Long,
) {
    fun title(language: String): String = if (language == "tr") titleTr else title

    /** ARGB, readable on that kind of theme (tested). */
    fun accent(isDark: Boolean): Long = if (isDark) onDark else onLight

    override fun toString() = id

    companion object {
        /** id | English | Turkish | emoji | colour on dark | colour on light. */
        val entries: List<ChapterTheme> = """
        first_pixels|First Pixels|İlk Pikseller|🟦|38FAE0|0A7667
        toy_box|Toy Box|Oyuncak Kutusu|🧸|FA9338|A0520D
        fruit_basket|Fruit Basket|Meyve Sepeti|🍓|FB516D|BD0F2C
        little_paws|Little Paws|Minik Patiler|🐾|FAC938|7F620A
        kitchen_shelf|Kitchen Shelf|Mutfak Rafı|🫖|38A9FA|0E6CAF
        neon_garden|Neon Garden|Neon Bahçe|🌷|38FA58|0A761C
        wardrobe|Wardrobe|Gardırop|🎩|D35BFB|910FBD
        on_wheels|On Wheels|Tekerlekler|🚗|FA563D|BD260F
        weather_report|Weather Report|Hava Durumu|⛅|38C9FA|0C7192
        sweet_shop|Sweet Shop|Şekerci|🧁|FA47B0|BD0F74
        deep_sea|Deep Sea|Derin Deniz|🐋|428FFA|0F58BD
        farm_morning|Farm Morning|Çiftlikte Sabah|🐓|FAB938|895F0B
        music_room|Music Room|Müzik Odası|🎸|AC74FB|580FBD
        desert_sun|Desert Sun|Çöl Güneşi|🌵|FAA938|925A0C
        sports_day|Sports Day|Spor Günü|🏆|79FA38|2E760A
        frozen_peaks|Frozen Peaks|Donmuş Zirveler|🐧|38D3FA|0B7089
        tool_shed|Tool Shed|Alet Kulübesi|🔨|FA7238|B8420F
        bird_song|Bird Song|Kuş Sesi|🦉|38FA99|0A7640
        camp_fire|Camp Fire|Kamp Ateşi|🏕️|FA7F38|AF490E
        night_city|Night City|Gece Şehri|🌃|FA38C9|BD0F91
        lost_jungle|Lost Jungle|Kayıp Orman|🌴|B9FA38|4F7109
        clockwork|Clockwork|Saat Gibi|⚙️|FA6538|BD380F
        fairy_forest|Fairy Forest|Peri Ormanı|🍄|38FA79|0A762E
        pirate_bay|Pirate Bay|Korsan Koyu|🏴‍☠️|3899FA|0F66BD
        sleeping_castle|Sleeping Castle|Uyuyan Şato|🏰|BF6AFB|740FBD
        outer_space|Outer Space|Uzay|🚀|9979FC|3B0FBD
        snow_day|Snow Day|Kar Tatili|⛄|38B9FA|0D6FA0
        bakery_street|Bakery Street|Fırın Sokağı|🥐|FA9F38|9C590D
        under_the_big_top|Under the Big Top|Sirk Çadırı|🎪|FB5664|BD0F1E
        dino_valley|Dino Valley|Dinozor Vadisi|🦕|58FA38|1C760A
        rainy_town|Rainy Town|Yağmurlu Kasaba|☔|568DFB|0F49BD
        ancient_nile|Ancient Nile|Antik Nil|🐫|FACD38|7F640A
        tea_garden|Tea Garden|Çay Bahçesi|🍵|89FA38|37760A
        mountain_rescue|Mountain Rescue|Dağ Kurtarma|🚁|FA5647|BD1E0F
        candle_house|The Candle House|Mumlu Ev|🕯️|B56FFB|660FBD
        coral_kingdom|Coral Kingdom|Mercan Krallığı|🐠|38FAF3|0A7672
        wild_west|Wild West|Vahşi Batı|🤠|FA8C38|A54F0D
        flower_market|Flower Market|Çiçek Pazarı|💐|FA4C95|BD0F58
        railway|The Long Railway|Uzun Demiryolu|🚂|FA5F38|BD320F
        arctic_night|Arctic Night|Kutup Gecesi|🌌|38FAC9|0A765B
        samurai_road|Samurai Road|Samuray Yolu|⛩️|FB5168|BD0F26
        book_attic|Book Attic|Kitap Tavanı|📚|FAB338|8E5E0B
        safari|Safari|Safari|🦁|FADA38|7B680A
        harbour_lights|Harbour Lights|Liman Işıkları|⚓|38B0FA|0E6EAA
        magic_school|Magic School|Sihir Okulu|🪄|DD4CFA|A00FBD
        olive_coast|Olive Coast|Zeytin Kıyısı|🫒|A9FA38|467109
        detective_street|Detective Street|Dedektif Sokağı|🔍|8383FC|0F0FBD
        carnival|Carnival|Karnaval|🎭|FA38DA|BD0FA0
        volcano_island|Volcano Island|Volkan Adası|🌋|FB5751|BD150F
        beehive|The Beehive|Arı Kovanı|🐝|FAD338|7B640A
        winter_market|Winter Market|Kış Pazarı|🎄|38FA69|0A7625
        moon_garden|Moon Garden|Ay Bahçesi|🌙|8F7EFC|260FBD
        kite_hill|Kite Hill|Uçurtma Tepesi|🪁|38E0FA|0B7484
        lost_city|The Lost City|Kayıp Şehir|🏛️|38FADA|0A7664
        puppet_theatre|Puppet Theatre|Kukla Tiyatrosu|🎎|FA7938|B3450F
        rice_fields|Rice Fields|Pirinç Tarlaları|🌾|C9FA38|577109
        hot_springs|Hot Springs|Kaplıca|♨️|38F3FA|0A7276
        rock_festival|Rock Festival|Rock Festivali|🤘|FA42BD|BD0F83
        windmill_plain|Windmill Plain|Değirmen Ovası|🌬️|F3FA38|696D09
        museum_night|Night at the Museum|Müzede Gece|🖼️|658AFB|0F3BBD
        grandmas_kitchen|Grandma's Kitchen|Babaannenin Mutfağı|🥧|FA6C38|B83C0F
        mushroom_planet|Mushroom Planet|Mantar Gezegeni|👽|F338FA|B70FBD
        river_journey|River Journey|Nehir Yolculuğu|🛶|38C6FA|0C6E92
        silk_road|The Silk Road|İpek Yolu|🐪|FAC038|89630B
        dragon_dance|Dragon Dance|Ejderha Dansı|🐉|FB565B|BD0F15
        time_machine|Time Machine|Zaman Makinesi|⏳|A674FB|4F0FBD
        tree_house|Tree House|Ağaç Ev|🌳|3FFA38|0D760A
        chess_kingdom|Chess Kingdom|Satranç Krallığı|♞|7486FB|0F26BD
        orchard|The Orchard|Meyve Bahçesi|🍎|69FA38|25760A
        ghost_ship|Ghost Ship|Hayalet Gemi|👻|38FAED|0A766F
        butterfly_house|Butterfly House|Kelebek Evi|🦋|FA38F3|B80FB2
        ice_cream_van|Ice Cream Van|Dondurma Arabası|🍦|FB5189|BD0F49
        old_radio|The Old Radio|Eski Radyo|📻|FA8638|AA4C0E
        penguin_post|Penguin Post|Penguen Postası|✉️|389FFA|0F69B8
        rainforest_choir|Rainforest Choir|Yağmur Ormanı Korosu|🐸|99FA38|40760A
        gold_rush|Gold Rush|Altına Hücum|⛏️|FAC638|84640B
        paper_world|Paper World|Kâğıt Dünya|🦢|38E7FA|0A747F
        sky_harbour|Sky Harbour|Gök Limanı|🎈|3D8FFA|0F5ABD
        robot_factory|Robot Factory|Robot Fabrikası|🤖|38DAFA|0B7084
        opera_house|Opera House|Opera Binası|🎼|C760FB|830FBD
        stone_age|Stone Age|Taş Devri|🔥|FA5838|BD2C0F
        monsoon_palace|Monsoon Palace|Muson Sarayı|🐘|FA42B7|BD0F7D
        north_pole|North Pole Express|Kuzey Kutbu|🧭|38C0FA|0C6D97
        alchemist|The Alchemist|Simyacı|⚗️|DAFA38|5C6D09
        fox_and_moon|The Fox and the Moon|Tilki ile Ay|🦊|FA9938|9C540D
        city_of_bridges|City of Bridges|Köprüler Şehri|🌉|6A87FB|0F32BD
        snow_leopard|Snow Leopard|Kar Leoparı|🐆|38A6FA|0F6CB3
        great_storm|The Great Storm|Büyük Fırtına|⛈️|7E86FC|0F1BBD
        clock_tower|The Clock Tower|Saat Kulesi|🕰️|FAE738|716709
        garden_of_statues|Garden of Statues|Heykeller Bahçesi|🗿|38FAA9|0A7649
        midnight_train|Midnight Train|Gece Yarısı Treni|🚆|B06FFB|600FBD
        whale_song|Whale Song|Balina Şarkısı|🐳|38B3FA|0D6DA5
        carpet_weaver|The Carpet Weaver|Halı Dokuyan|🧶|FB517B|BD0F3B
        last_dragon|The Last Dragon|Son Ejderha|🐲|38FA48|0A7613
        constellations|Constellations|Takımyıldızlar|✨|8B83FC|1B0FBD
        four_seasons|Four Seasons|Dört Mevsim|🍂|FAA638|975B0C
        great_library|The Great Library|Büyük Kütüphane|🏺|FAE038|76670A
        grand_gallery|Grand Gallery|Büyük Galeri|🎨|FADD38|76660A
        rebuilt_world|The World We Built|Kurduğumuz Dünya|🌍|38FAB9|0A7652
        last_pixel|The Last Pixel|Son Piksel|💎|38FAE7|0A766B
        """.trimIndent().lines().map { line ->
            val (id, title, titleTr, icon, dark) = line.split("|")
            ChapterTheme(id, title, titleTr, icon, argb(dark), argb(line.substringAfterLast("|")))
        }

        private fun argb(hex: String): Long = 0xFF000000 or hex.toLong(16)

        /** Chapter numbers start at 1; more chapters than themes start over. */
        fun of(chapter: Int): ChapterTheme = entries[(chapter - 1).coerceAtLeast(0) % entries.size]
    }
}
