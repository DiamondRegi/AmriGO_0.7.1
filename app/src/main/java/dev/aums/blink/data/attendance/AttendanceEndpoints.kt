package dev.aums.blink.data.attendance

import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * AUMS attendance page and the form actions it accepts.
 * Every portal path/action used by attendance lives here.
 */
object AttendanceEndpoints {

    const val ACTION_CHANGE_SEMESTER = "UMS-ATD_CHANGESEM_ATDREPORTSTUD_SCREEN"
    const val ACTION_SHOW_SUMMARY = "UMS-ATD_SHOW_ATDSUMMARY_SCREEN"

    const val FIELD_PAGE_REF_INDEX = "Page_refIndex_hidden"
    const val FIELD_ACTION = "htmlPageTopContainer_action"
    const val FIELD_SEMESTER = "htmlPageTopContainer_selectSem"
    const val FIELD_COURSE = "htmlPageTopContainer_selectCourse"
    const val FIELD_TYPE = "htmlPageTopContainer_selectType"
    const val FIELD_STATUS = "htmlPageTopContainer_status"
    const val FIELD_NOTIFY = "htmlPageTopContainer_notify"

    val pageUrl: HttpUrl =
        "${dev.aums.blink.data.auth.PortalEndpoints.BASE_URL}/aums/Jsp/Attendance/AttendanceReportStudent.jsp"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("action", "UMS-ATD_INIT_ATDREPORTSTUD_SCREEN")
            .addQueryParameter("isMenu", "true")
            .build()

    fun formBody(action: String, semesterId: String): FormBody =
        FormBody.Builder()
            .add(FIELD_PAGE_REF_INDEX, "1")
            .add(FIELD_ACTION, action)
            .add(FIELD_SEMESTER, semesterId)
            .add(FIELD_COURSE, "0")
            .add(FIELD_TYPE, "0")
            .add(FIELD_STATUS, "")
            .add(FIELD_NOTIFY, "I")
            .build()
}
