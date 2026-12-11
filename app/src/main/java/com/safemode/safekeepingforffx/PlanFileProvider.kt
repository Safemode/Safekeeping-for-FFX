package com.safemode.safekeepingforffx

import android.net.Uri
import androidx.core.content.FileProvider
import com.safemode.safekeepingforffx.data.SFFX_MIME
import com.safemode.safekeepingforffx.data.isSffxName

/**
 * Hands out the plan files the planner sends. Android doesn't know the `.sffx` extension, so a plain
 * [FileProvider] would report these files as generic binary data; this one reports [SFFX_MIME].
 */
class PlanFileProvider : FileProvider() {
    override fun getType(uri: Uri): String? =
        if (uri.isSffxFile()) SFFX_MIME else super.getType(uri)

    /**
     * What Android 14 and later answer an app that asks for the type without read access yet, which
     * [FileProvider] always gives as binary data. The type gives nothing away, so it is the same
     * answer as [getType].
     */
    override fun getTypeAnonymous(uri: Uri): String? =
        if (uri.isSffxFile()) SFFX_MIME else super.getTypeAnonymous(uri)

    private fun Uri.isSffxFile(): Boolean = isSffxName(lastPathSegment.orEmpty())
}
