package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.WaitingUpload
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.upload_failed_description
import com.rendyhd.vicu.resources.upload_uploading_description
import com.rendyhd.vicu.resources.upload_uploading_status
import com.rendyhd.vicu.resources.upload_waiting_description
import com.rendyhd.vicu.resources.upload_waiting_failed
import com.rendyhd.vicu.resources.upload_waiting_into_notes
import com.rendyhd.vicu.resources.upload_waiting_queued
import com.rendyhd.vicu.resources.upload_waiting_queued_count
import com.rendyhd.vicu.resources.upload_waiting_refused
import com.rendyhd.vicu.resources.upload_waiting_status

/** What the app says about files waiting to upload, in the language shown; the desktop uses the same English. */
object WaitingUploadText {
    /** The snackbar after a file was kept for later. */
    fun queued(fileName: String): UiText = UiText.Res(Res.string.upload_waiting_queued, fileName)

    /** Quick add's confirmation adds this when files were kept for later. */
    fun queuedCount(count: Int): UiText = UiText.Plural(Res.plurals.upload_waiting_queued_count, count)

    /** The line under the file name in the task's attachments; the server's reason as it came. */
    fun status(upload: WaitingUpload): UiText = when {
        upload.failed -> UiText.Res(Res.string.upload_waiting_failed, upload.error ?: UiText.Res(Res.string.upload_waiting_refused))
        upload.intoNotes -> UiText.Res(Res.string.upload_waiting_into_notes)
        else -> UiText.Res(Res.string.upload_waiting_status, formatByteSize(upload.fileSize))
    }

    /** The line under the name of a file being sent now. */
    fun uploading(size: Long): UiText = UiText.Res(Res.string.upload_uploading_status, formatByteSize(size))

    /** What a screen reader says for a file being sent now. */
    fun uploadingDescription(fileName: String): UiText = UiText.Res(Res.string.upload_uploading_description, fileName)

    /** What a screen reader says for the row. */
    fun description(upload: WaitingUpload): UiText =
        UiText.Res(if (upload.failed) Res.string.upload_failed_description else Res.string.upload_waiting_description, upload.fileName)
}
