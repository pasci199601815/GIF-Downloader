package io.github.pasci199601815.twittergifconverter

import androidx.annotation.StringRes

enum class ConversionError(@StringRes val message: Int) {
    BAD_LINK(R.string.error_bad_link),
    POST_UNAVAILABLE(R.string.error_post_unavailable),
    NO_GIF(R.string.error_no_gif),
    NETWORK(R.string.error_network),
    SERVICE(R.string.error_service),
    DOWNLOAD(R.string.error_download),
    CONVERT(R.string.error_convert),
    FOLDER(R.string.error_folder),
    STORAGE(R.string.error_storage),
}

class ConversionException(val error: ConversionError, cause: Throwable? = null) :
    Exception(error.name, cause)
