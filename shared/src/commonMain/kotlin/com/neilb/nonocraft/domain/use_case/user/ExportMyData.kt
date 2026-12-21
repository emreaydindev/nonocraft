package com.neilb.nonocraft.domain.use_case.user

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.repository.UserRepository

/** The player's data as a JSON document to save or share. */
class ExportMyData(private val repository: UserRepository) {
    suspend operator fun invoke(): Resource<String> = repository.exportData()
}
