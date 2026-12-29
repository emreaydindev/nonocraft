package com.neilb.nonocraft.domain.use_case.user

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.CraftDraft
import com.neilb.nonocraft.domain.repository.UserRepository

/** Makes a draft the player's avatar without publishing it; returns the avatar's id. */
class SetAvatarDrawing(private val repository: UserRepository) {
    suspend operator fun invoke(draft: CraftDraft): Resource<String> = repository.setAvatarDrawing(draft)
}
