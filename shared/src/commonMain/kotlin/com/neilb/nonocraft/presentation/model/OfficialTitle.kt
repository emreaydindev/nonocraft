package com.neilb.nonocraft.presentation.model

import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.model.PictureNames
import com.neilb.nonocraft.domain.model.Puzzle

/**
 * How a campaign level or a daily is called: "Level 5" or its day. The picture's [name] is the answer, so it
 * is only there once the player solved it (D§8). Community posts keep their own title and have none of this.
 */
data class OfficialTitle(val level: Int?, val day: String?, val name: String?)

val PostItem.officialTitle: OfficialTitle?
    get() = if (!isOfficial) null
    else OfficialTitle(CampaignProgress.levelOf(id), dailyDate, PictureNames.secretName(title).takeIf { isSolved || bestRating != null })

/** Without the name: for titles while playing and for links to someone who hasn't solved it. */
fun Puzzle.unnamedTitle(): OfficialTitle? {
    val level = CampaignProgress.levelOf(id)
    if (level == null && dailyDate == null && type != "level" && type != "daily") return null
    return OfficialTitle(level, dailyDate, name = null)
}

/** How the player's guess at the picture turned out, shown with the answer on the win dialog. */
enum class GuessResult { NONE, RIGHT, WRONG }
