package com.safemode.safekeepingforffx

import android.net.Uri
import androidx.core.content.FileProvider

/** The extension of a Sphere Grid plan file. Matched in the manifest's intent filters too. */
const val PLAN_FILE_EXTENSION = "sffx"

/**
 * The type a plan file is sent as. Mail, chat and cloud apps keep the type the sender gave, so a
 * plan opened from one of them comes back to the app by this type. Matched in the manifest too.
 */
const val PLAN_FILE_MIME = "application/vnd.safekeepingforffx.plan+json"

/**
 * Hands out the plan files the planner sends. Android doesn't know the `.sffx` extension, so a plain
 * [FileProvider] would report these files as generic binary data; this one reports [PLAN_FILE_MIME].
 */
class PlanFileProvider : FileProvider() {
    override fun getType(uri: Uri): String? =
        if (uri.isPlanFile()) PLAN_FILE_MIME else super.getType(uri)

    /**
     * What Android 14 and later answer an app that asks for the type without read access yet, which
     * [FileProvider] always gives as binary data. A plan's type gives nothing away, so it is the same
     * answer as [getType].
     */
    override fun getTypeAnonymous(uri: Uri): String? =
        if (uri.isPlanFile()) PLAN_FILE_MIME else super.getTypeAnonymous(uri)

    private fun Uri.isPlanFile(): Boolean =
        lastPathSegment.orEmpty().endsWith(".$PLAN_FILE_EXTENSION", ignoreCase = true)
}
