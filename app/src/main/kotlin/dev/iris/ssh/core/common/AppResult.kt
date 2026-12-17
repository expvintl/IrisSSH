package dev.iris.ssh.core.common

/** 领域层统一返回值：成功携带数据，失败携带可展示的错误。 */
sealed interface AppResult<out T> {
    data class Success<T>(val value: T) : AppResult<T>
    data class Failure(val error: AppError) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(value))
    is AppResult.Failure -> this
}

fun <T> AppResult<T>.getOrNull(): T? = (this as? AppResult.Success)?.value

/** 面向用户的错误分类；文案在 UI 层本地化。 */
sealed class AppError(message: String? = null, cause: Throwable? = null) : Exception(message, cause) {
    data class Network(val host: String, override val cause: Throwable? = null) : AppError("network", cause)
    data class Authentication(val attempts: Int) : AppError("authentication")
    data class HostKeyChanged(val host: String) : AppError("host_key_changed")
    data class Storage(override val cause: Throwable? = null) : AppError("storage", cause)
    data class Permission(val permission: String) : AppError("permission")
    data class Unexpected(override val cause: Throwable? = null) : AppError("unexpected", cause)
}

