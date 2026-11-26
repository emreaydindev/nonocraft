package com.neilb.nonocraft.common

sealed class Resource<T>(val data: T? = null, open val error: AppError? = null) {
    class Success<T>(data: T) : Resource<T>(data)
    class Error<T>(override val error: AppError, data: T? = null) : Resource<T>(data, error) {
        constructor(code: ErrorCode, data: T? = null) : this(AppError(code), data)
    }
    class Loading<T>(data: T? = null) : Resource<T>(data)
}

/** Maps a successful result's data; errors and loading pass through. */
inline fun <T, R> Resource<T>.mapData(transform: (T) -> R): Resource<R> = when (this) {
    is Resource.Success -> Resource.Success(transform(data!!))
    is Resource.Error -> Resource.Error(error)
    is Resource.Loading -> Resource.Loading()
}
