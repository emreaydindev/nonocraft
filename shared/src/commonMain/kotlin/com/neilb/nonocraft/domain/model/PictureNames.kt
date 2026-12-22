package com.neilb.nonocraft.domain.model

/**
 * The name of a level's or daily's picture. Hand-made drawings bring both languages ([turkish]); older ones
 * have one name, which [PictureNames] translates.
 */
data class PictureName(val text: String, val turkish: String? = null) {
    /** "Tree" / "Ağaç". */
    fun label(language: String): String =
        if (turkish == null) PictureNames.label(text, language) else if (language == "tr") turkish else text

    /** For the sentence "It's …"; null when the name is a title of its own ("Rooster at Dawn") and stands alone. */
    fun phrase(language: String): String? = if (turkish == null) PictureNames.phrase(text, language) else null
}

/**
 * What a level or daily shows. The server keeps one title per puzzle (English; older dailies are Turkish),
 * so the names are translated here for the win dialog and the lists (D§8).
 * Add the names of new levels when they are seeded; an unknown name is shown as it is.
 */
object PictureNames {
    private class Entry(val en: String, val tr: String)

    private val PLACEHOLDER = Regex("(?:level \\d+|daily \\d{4}-\\d{2}-\\d{2})", RegexOption.IGNORE_CASE)

    private val ARTICLES = setOf("a", "an", "the", "bir")
    private val FOLD = mapOf('ı' to 'i', 'ş' to 's', 'ğ' to 'g', 'ç' to 'c', 'ö' to 'o', 'ü' to 'u', 'â' to 'a', 'î' to 'i', 'û' to 'u')

    /** English | Turkish. */
    private val names: List<Entry> = """
        cat|kedi
        lighthouse|deniz feneri
        rocket|roket
        owl|baykuş
        teapot|çaydanlık
        sailboat|yelkenli
        mushroom|mantar
        guitar|gitar
        penguin|penguen
        cactus|kaktüs
        umbrella|şemsiye
        fox|tilki
        crown|taç
        whale|balina
        bicycle|bisiklet
        apple|elma
        castle|kale
        rabbit|tavşan
        lantern|fener
        turtle|kaplumbağa
        ice cream|dondurma
        anchor|çapa
        elephant|fil
        key|anahtar
        butterfly|kelebek
        windmill|yel değirmeni
        dog|köpek
        trophy|kupa
        pineapple|ananas
        robot|robot
        duck|ördek
        campfire|kamp ateşi
        horse|at
        snowman|kardan adam
        helicopter|helikopter
        fish|balık
        boot|çizme
        dinosaur|dinozor
        bell|çan
        palm tree|palmiye
        camera|kamera
        bear|ayı
        cupcake|kek
        chess knight|satranç atı
        dolphin|yunus
        telescope|teleskop
        rooster|horoz
        tent|çadır
        pear|armut
        violin|keman
        snail|salyangoz
        hot air balloon|sıcak hava balonu
        hat|şapka
        squirrel|sincap
        watering can|sulama kabı
        shark|köpek balığı
        house|ev
        rose|gül
        truck|kamyon
        swan|kuğu
        cherry|kiraz
        microphone|mikrofon
        giraffe|zürafa
        coffee cup|kahve fincanı
        airplane|uçak
        hedgehog|kirpi
        hourglass|kum saati
        octopus|ahtapot
        carrot|havuç
        tractor|traktör
        parrot|papağan
        star|yıldız
        acorn|meşe palamudu
        piano|piyano
        kangaroo|kanguru
        bridge|köprü
        strawberry|çilek
        knight helmet|şövalye miğferi
        seahorse|denizatı
        pumpkin|bal kabağı
        train|tren
        panda|panda
        candle|mum
        eagle|kartal
        wine glass|şarap kadehi
        crab|yengeç
        mountain|dağ
        backpack|sırt çantası
        flamingo|flamingo
        tulip|lale
        submarine|denizaltı
        lion|aslan
        scissors|makas
        banana|muz
        dragon|ejderha
        pine tree|çam ağacı
        ladybug|uğur böceği
        trumpet|trompet
        camel|deve
        gift box|hediye kutusu
        frog|kurbağa
        clock|saat
        pirate ship|korsan gemisi
        bee|arı
        hammer|çekiç
        unicorn|tek boynuzlu at
        avocado|avokado
        skateboard|kaykay
        tree|ağaç
        heart|kalp
        flower|çiçek
        sun|güneş
        moon|ay
    """.trimIndent().lines().map { line ->
        val parts = line.split("|")
        Entry(parts[0], parts[1])
    }

    private val byKey: Map<String, Entry> = buildMap {
        names.forEach { e -> put(key(e.tr), e) }
        names.forEach { e -> put(key(e.en), e) }
    }

    /** The real name behind [title]; null for "Level 5", "Daily 2026-12-22" and blanks, which name nothing. */
    fun secretName(title: String, turkish: String? = null): PictureName? =
        title.trim().takeIf { it.isNotEmpty() && !PLACEHOLDER.matches(it) }?.let { PictureName(it, turkish?.takeIf(String::isNotBlank)) }

    /** "Tree" / "Ağaç". */
    fun label(name: String, language: String): String {
        val entry = byKey[key(name)] ?: return name
        return if (language == "tr") entry.tr.replaceFirstChar { if (it == 'i') "İ" else it.uppercase() }
        else entry.en.split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
    }

    /** For the sentence "It's …" / "Bu bir …": "a tree", "an owl" / "ağaç". */
    fun phrase(name: String, language: String): String {
        val entry = byKey[key(name)]
        if (language == "tr") return entry?.tr ?: name
        val en = entry?.en ?: name
        return when {
            en == "scissors" -> "a pair of scissors"
            en == "unicorn" -> "a unicorn"
            en == "hourglass" || en.first().lowercaseChar() in "aeiou" -> "an $en"
            else -> "a $en"
        }
    }

    private fun key(text: String): String {
        val folded = text.trim().replace('İ', 'i').replace('I', 'i').lowercase().map { FOLD[it] ?: it }.joinToString("")
        val words = folded.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
        val kept = if (words.size > 1 && words.first() in ARTICLES) words.drop(1) else words
        val joined = kept.joinToString("")
        return if (joined.length > 3 && joined.endsWith("s") && !joined.endsWith("ss")) joined.dropLast(1) else joined
    }
}
