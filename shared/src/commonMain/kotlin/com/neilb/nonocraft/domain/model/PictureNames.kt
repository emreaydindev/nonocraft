package com.neilb.nonocraft.domain.model

/**
 * What a level or daily shows. The server keeps one title per puzzle (English; older dailies are Turkish),
 * so the names are translated here, and a player's guess counts in either language (D§8).
 * Add the names of new levels when they are seeded; an unknown name is shown as it is.
 */
object PictureNames {
    private class Entry(val en: String, val tr: String, val others: List<String>)

    private val PLACEHOLDER = Regex("(?:level \\d+|daily \\d{4}-\\d{2}-\\d{2})", RegexOption.IGNORE_CASE)

    private val ARTICLES = setOf("a", "an", "the", "bir")
    private val FOLD = mapOf('ı' to 'i', 'ş' to 's', 'ğ' to 'g', 'ç' to 'c', 'ö' to 'o', 'ü' to 'u', 'â' to 'a', 'î' to 'i', 'û' to 'u')

    /** English | Turkish | other words that count as a right guess. */
    private val names: List<Entry> = """
        cat|kedi|kitten,kitty
        lighthouse|deniz feneri|fener
        rocket|roket|spaceship,uzay gemisi
        owl|baykuş
        teapot|çaydanlık|demlik,kettle
        sailboat|yelkenli|boat,ship,sailing boat,tekne,gemi
        mushroom|mantar
        guitar|gitar
        penguin|penguen
        cactus|kaktüs
        umbrella|şemsiye
        fox|tilki
        crown|taç
        whale|balina
        bicycle|bisiklet|bike
        apple|elma
        castle|kale|şato
        rabbit|tavşan|bunny,hare
        lantern|fener|lamp,lamba
        turtle|kaplumbağa|tortoise
        ice cream|dondurma|ice cream cone
        anchor|çapa
        elephant|fil
        key|anahtar
        butterfly|kelebek
        windmill|yel değirmeni|değirmen,mill
        dog|köpek|puppy
        trophy|kupa|cup
        pineapple|ananas
        robot|robot
        duck|ördek
        campfire|kamp ateşi|fire,ateş,bonfire
        horse|at
        snowman|kardan adam
        helicopter|helikopter
        fish|balık
        boot|çizme|shoe,bot,ayakkabı
        dinosaur|dinozor|t rex,trex,dino
        bell|çan|zil
        palm tree|palmiye|palm,tree,ağaç
        camera|kamera|fotoğraf makinesi
        bear|ayı|teddy bear
        cupcake|kek|muffin,cake
        chess knight|satranç atı|knight,horse,at
        dolphin|yunus
        telescope|teleskop
        rooster|horoz|chicken,tavuk
        tent|çadır
        pear|armut
        violin|keman|fiddle
        snail|salyangoz
        hot air balloon|sıcak hava balonu|balloon,air balloon,balon
        hat|şapka
        squirrel|sincap
        watering can|sulama kabı|süzgeç,ibrik
        shark|köpek balığı
        house|ev|home
        rose|gül|flower,çiçek
        truck|kamyon|lorry
        swan|kuğu
        cherry|kiraz|cherries
        microphone|mikrofon|mic
        giraffe|zürafa
        coffee cup|kahve fincanı|cup,mug,coffee,fincan,kupa,kahve
        airplane|uçak|plane,aeroplane
        hedgehog|kirpi
        hourglass|kum saati
        octopus|ahtapot
        carrot|havuç
        tractor|traktör
        parrot|papağan
        star|yıldız
        acorn|meşe palamudu|palamut
        piano|piyano
        kangaroo|kanguru
        bridge|köprü
        strawberry|çilek
        knight helmet|şövalye miğferi|helmet,knight,miğfer,kask,şövalye
        seahorse|denizatı|deniz atı
        pumpkin|bal kabağı|kabak,balkabağı
        train|tren
        panda|panda
        candle|mum
        eagle|kartal
        wine glass|şarap kadehi|glass,wine,kadeh
        crab|yengeç
        mountain|dağ|mountains
        backpack|sırt çantası|bag,çanta,rucksack
        flamingo|flamingo
        tulip|lale|flower,çiçek
        submarine|denizaltı
        lion|aslan
        scissors|makas
        banana|muz
        dragon|ejderha
        pine tree|çam ağacı|tree,pine,christmas tree,ağaç,çam
        ladybug|uğur böceği|ladybird
        trumpet|trompet
        camel|deve
        gift box|hediye kutusu|gift,present,hediye
        frog|kurbağa
        clock|saat|watch
        pirate ship|korsan gemisi|ship,boat,gemi
        bee|arı
        hammer|çekiç
        unicorn|tek boynuzlu at|unikorn
        avocado|avokado
        skateboard|kaykay
        tree|ağaç
        heart|kalp
        flower|çiçek
        sun|güneş
        moon|ay
    """.trimIndent().lines().map { line ->
        val parts = line.split("|")
        Entry(parts[0], parts[1], parts.getOrNull(2)?.split(",").orEmpty())
    }

    private val byKey: Map<String, Entry> = buildMap {
        names.forEach { e -> put(key(e.tr), e) }
        names.forEach { e -> put(key(e.en), e) }
    }

    /** The real name behind [title]; null for "Level 5", "Daily 2026-12-22" and blanks, which name nothing. */
    fun secretName(title: String): String? = title.trim().takeIf { it.isNotEmpty() && !PLACEHOLDER.matches(it) }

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

    /** Whether [guess] names the picture, in either language; articles, plurals, accents and small typos don't matter. */
    fun matches(guess: String, name: String): Boolean {
        val g = key(guess)
        if (g.isEmpty()) return false
        val entry = byKey[key(name)]
        val accepted = if (entry == null) listOf(key(name)) else (listOf(entry.en, entry.tr) + entry.others).map(::key)
        if (g in accepted) return true
        // "mouse" is not a misspelt "house": a word we know means itself.
        if (g in byKey) return false
        return accepted.any { it.length >= 5 && distance(g, it) <= if (it.length >= 8) 2 else 1 }
    }

    private fun key(text: String): String {
        val folded = text.trim().replace('İ', 'i').replace('I', 'i').lowercase().map { FOLD[it] ?: it }.joinToString("")
        val words = folded.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
        val kept = if (words.size > 1 && words.first() in ARTICLES) words.drop(1) else words
        val joined = kept.joinToString("")
        return if (joined.length > 3 && joined.endsWith("s") && !joined.endsWith("ss")) joined.dropLast(1) else joined
    }

    /** Edits between two words: a wrong, missing or extra letter, or two neighbours swapped. */
    private fun distance(a: String, b: String): Int {
        val d = Array(a.length + 1) { i -> IntArray(b.length + 1) { j -> if (i == 0) j else if (j == 0) i else 0 } }
        for (i in 1..a.length) for (j in 1..b.length) {
            d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1)
        }
        return d[a.length][b.length]
    }
}
