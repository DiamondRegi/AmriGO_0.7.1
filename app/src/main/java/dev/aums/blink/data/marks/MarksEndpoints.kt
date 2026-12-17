package dev.aums.blink.data.marks

import dev.aums.blink.data.auth.PortalEndpoints
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * AUMS View Published Marks page and the form action it accepts.
 * Only the semester-selection action is needed for the published marks matrix.
 */
object MarksEndpoints {

    const val ACTION_SELECT_SEMESTER = "UMS-EVAL_STUDMARKVIEW_SELSEM_SCREEN"

    const val FIELD_PAGE_REF_INDEX = "Page_refIndex_hidden"
    const val FIELD_ACTION = "htmlPageTopContainer_action"
    const val FIELD_SEMESTER = "htmlPageTopContainer_selectStep"
    const val FIELD_STATUS = "htmlPageTopContainer_status"
    const val FIELD_NOTIFY = "htmlPageTopContainer_notify"

    val pageUrl: HttpUrl =
        "${PortalEndpoints.BASE_URL}/aums/Jsp/Marks/ViewPublishedMark.jsp"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("action", "UMS-EVAL_STUDMARKVIEW_INIT_SCREEN")
            .addQueryParameter("isMenu", "true")
            .build()

    fun formBody(semesterId: String): FormBody =
        FormBody.Builder()
            .add(FIELD_PAGE_REF_INDEX, "1")
            .add(FIELD_ACTION, ACTION_SELECT_SEMESTER)
            .add(FIELD_SEMESTER, semesterId)
            .add(FIELD_STATUS, "")
            .add(FIELD_NOTIFY, "I")
            .build()
}
