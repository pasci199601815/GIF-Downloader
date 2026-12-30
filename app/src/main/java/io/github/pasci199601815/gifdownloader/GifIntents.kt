package io.github.pasci199601815.gifdownloader

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import io.github.pasci199601815.gifdownloader.save.GifStore

fun openGif(uri: Uri): Intent = Intent(Intent.ACTION_VIEW)
    .setDataAndType(uri, GifStore.MIME_TYPE)
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

fun shareGifs(uris: List<Uri>): Intent {
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
    }
    intent.type = GifStore.MIME_TYPE
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    intent.clipData = ClipData.newRawUri(null, uris.first()).apply {
        uris.drop(1).forEach { addItem(ClipData.Item(it)) }
    }
    return Intent.createChooser(intent, null)
}
