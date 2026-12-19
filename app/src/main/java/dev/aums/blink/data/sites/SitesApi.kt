package dev.aums.blink.data.sites

import dev.aums.blink.data.auth.CasLoginParser
import dev.aums.blink.data.auth.PortalEndpoints
import java.io.IOException
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/**
 * Direct portal HTTP for Sites resources and assignments.
 *
 * A CAS login alone does not establish the portal/Sakai session. Every public
 * entry point first follows `/portal/login` (which sets the portal session
 * cookies) and then uses the same authenticated OkHttp client/cookie jar as
 * attendance and marks.
 */
class SitesApi(
    private val httpClientProvider: () -> OkHttpClient,
    private val endpoints: SitesEndpoints = SitesEndpoints,
) {

    suspend fun fetchSites(): SitesApiResult<List<SiteTerm>> = withContext(Dispatchers.IO) {
        when (val portal = ensurePortal()) {
            is HttpOutcome.Success -> {
                val terms = SitesParser.parseSites(portal.html)
                if (terms == null) {
                    SitesApiResult.Failure(SitesError.PORTAL_CHANGED)
                } else {
                    SitesApiResult.Success(terms)
                }
            }

            HttpOutcome.SessionExpired -> SitesApiResult.SessionExpired
            HttpOutcome.SessionConflict -> SitesApiResult.SessionConflict
            is HttpOutcome.Failure -> SitesApiResult.Failure(portal.error, portal.message)
        }
    }

    suspend fun fetchTools(siteId: String): SitesApiResult<SiteToolLinks> =
        withContext(Dispatchers.IO) {
            when (val portal = ensurePortal()) {
                is HttpOutcome.Success -> {
                    val url = endpoints.portalSiteUrl(siteId)
                    when (val outcome = executeHtml(get(url))) {
                        is HttpOutcome.Success -> {
                            val tools = SitesParser.parseTools(
                                html = outcome.html,
                                baseUrl = outcome.finalUrl.toString(),
                            )
                            if (tools == null) {
                                SitesApiResult.Failure(SitesError.PORTAL_CHANGED)
                            } else {
                                SitesApiResult.Success(tools)
                            }
                        }

                        HttpOutcome.SessionExpired -> SitesApiResult.SessionExpired
                        HttpOutcome.SessionConflict -> SitesApiResult.SessionConflict
                        is HttpOutcome.Failure ->
                            SitesApiResult.Failure(outcome.error, outcome.message)
                    }
                }

                HttpOutcome.SessionExpired -> SitesApiResult.SessionExpired
                HttpOutcome.SessionConflict -> SitesApiResult.SessionConflict
                is HttpOutcome.Failure -> SitesApiResult.Failure(portal.error, portal.message)
            }
        }

    suspend fun fetchResourceDirectory(
        url: String,
        path: String,
    ): SitesApiResult<ResourceDirectory> = withContext(Dispatchers.IO) {
        val requestUrl = url.toHttpUrlOrNull()
            ?: return@withContext SitesApiResult.Failure(SitesError.PORTAL_CHANGED)
        when (val portal = ensurePortal()) {
            is HttpOutcome.Success -> {
                when (val outcome = executeHtml(get(requestUrl))) {
                    is HttpOutcome.Success -> {
                        val directory = SitesParser.parseResourceDirectory(
                            html = outcome.html,
                            baseUrl = outcome.finalUrl.toString(),
                            path = path,
                            fetchedAt = System.currentTimeMillis(),
                        )
                        if (directory == null) {
                            SitesApiResult.Failure(SitesError.PORTAL_CHANGED)
                        } else {
                            SitesApiResult.Success(directory)
                        }
                    }

                    HttpOutcome.SessionExpired -> SitesApiResult.SessionExpired
                    HttpOutcome.SessionConflict -> SitesApiResult.SessionConflict
                    is HttpOutcome.Failure -> SitesApiResult.Failure(outcome.error, outcome.message)
                }
            }

            HttpOutcome.SessionExpired -> SitesApiResult.SessionExpired
            HttpOutcome.SessionConflict -> SitesApiResult.SessionConflict
            is HttpOutcome.Failure -> SitesApiResult.Failure(portal.error, portal.message)
        }
    }

    suspend fun fetchAssignments(toolUrl: String): SitesApiResult<List<AssignmentSummary>> =
        withContext(Dispatchers.IO) {
            val requestUrl = SitesEndpoints.assignmentListUrl(toolUrl)
                ?.toHttpUrlOrNull()
                ?: return@withContext SitesApiResult.Failure(SitesError.PORTAL_CHANGED)
            when (val portal = ensurePortal()) {
                is HttpOutcome.Success -> {
                    when (val outcome = executeHtml(get(requestUrl))) {
                        is HttpOutcome.Success -> {
                            val assignments = SitesParser.parseAssignments(
                                html = outcome.html,
                                baseUrl = outcome.finalUrl.toString(),
                            )
                            if (assignments == null) {
                                SitesApiResult.Failure(SitesError.PORTAL_CHANGED)
                            } else {
                                SitesApiResult.Success(assignments)
                            }
                        }

                        HttpOutcome.SessionExpired -> SitesApiResult.SessionExpired
                        HttpOutcome.SessionConflict -> SitesApiResult.SessionConflict
                        is HttpOutcome.Failure ->
                            SitesApiResult.Failure(outcome.error, outcome.message)
                    }
                }

                HttpOutcome.SessionExpired -> SitesApiResult.SessionExpired
                HttpOutcome.SessionConflict -> SitesApiResult.SessionConflict
                is HttpOutcome.Failure -> SitesApiResult.Failure(portal.error, portal.message)
            }
        }

    suspend fun fetchAssignmentDetail(detailUrl: String): SitesApiResult<AssignmentDetail> =
        withContext(Dispatchers.IO) {
            val requestUrl = detailUrl.toHttpUrlOrNull()
                ?: return@withContext SitesApiResult.Failure(SitesError.PORTAL_CHANGED)
            when (val portal = ensurePortal()) {
                is HttpOutcome.Success -> detailFrom(executeHtml(get(requestUrl)), detailUrl)
                HttpOutcome.SessionExpired -> SitesApiResult.SessionExpired
                HttpOutcome.SessionConflict -> SitesApiResult.SessionConflict
                is HttpOutcome.Failure -> SitesApiResult.Failure(portal.error, portal.message)
            }
        }

    suspend fun saveDraft(
        detailUrl: String,
        text: String,
        files: List<SiteUploadFile>,
    ): SitesApiResult<AssignmentDetail> = withContext(Dispatchers.IO) {
        mutateAssignment(detailUrl, text, files, finalize = false)
    }

    suspend fun submitFinal(
        detailUrl: String,
        text: String,
        files: List<SiteUploadFile>,
    ): SitesApiResult<AssignmentDetail> = withContext(Dispatchers.IO) {
        mutateAssignment(detailUrl, text, files, finalize = true)
    }

    /**
     * Removes an attachment already saved on a draft submission. Mirrors the
     * Sakai page: first posts `option=removeAttachment` with
     * `currentAttachment` set to the file id (which only edits the tool
     * session's working attachment list), then posts `option=save` so the
     * removal is actually persisted to the draft before reloading the detail.
     */
    suspend fun removeAttachment(
        detailUrl: String,
        attachmentId: String,
        text: String,
        files: List<SiteUploadFile> = emptyList(),
    ): SitesApiResult<AssignmentDetail> = withContext(Dispatchers.IO) {
        when (val portal = ensurePortal()) {
            is HttpOutcome.Success -> Unit
            HttpOutcome.SessionExpired -> return@withContext SitesApiResult.SessionExpired
            HttpOutcome.SessionConflict -> return@withContext SitesApiResult.SessionConflict
            is HttpOutcome.Failure -> return@withContext SitesApiResult.Failure(
                portal.error,
                portal.message,
            )
        }

        val initialDetail = when (val loaded = loadDetail(detailUrl)) {
            is DetailLoad.Loaded -> loaded.detail
            DetailLoad.SessionExpired -> return@withContext SitesApiResult.SessionExpired
            DetailLoad.SessionConflict -> return@withContext SitesApiResult.SessionConflict
            is DetailLoad.Failed -> return@withContext SitesApiResult.Failure(
                loaded.error,
                loaded.message,
            )
        }
        var currentForm = initialDetail.submissionForm
            ?: return@withContext SitesApiResult.Failure(
                SitesError.ACTION_REJECTED,
                "This attachment can't be removed right now.",
            )

        // Upload any replacement files the student already picked so a draft
        // that must keep at least one attachment can still swap out its last
        // file in a single action.
        for (file in files) {
            val uploadOutcome = postMultipart(
                form = currentForm,
                option = "cancel",
                text = null,
                textareaName = currentForm.textareaName,
                includeText = false,
                extraQuery = mapOf(
                    "sakai_action" to "doAttachUpload",
                    "panel" to "Main",
                ),
                file = file,
            )
            when (uploadOutcome) {
                HttpOutcome.SessionExpired -> return@withContext SitesApiResult.Failure(
                    SitesError.SESSION_EXPIRED,
                    "Your session expired during upload. Refresh and try again.",
                )

                HttpOutcome.SessionConflict -> return@withContext SitesApiResult.SessionConflict
                is HttpOutcome.Failure -> return@withContext SitesApiResult.Failure(
                    uploadOutcome.error,
                    uploadOutcome.message,
                )

                is HttpOutcome.Success -> {
                    val uploadErrors = SitesParser.parseActionErrors(uploadOutcome.html)
                    if (uploadErrors.isNotEmpty()) {
                        return@withContext SitesApiResult.Failure(
                            SitesError.ACTION_REJECTED,
                            uploadErrors.joinToString("\n"),
                        )
                    }
                    val updatedForm = SitesParser.parseSubmissionForm(
                        html = uploadOutcome.html,
                        baseUrl = uploadOutcome.finalUrl.toString(),
                    )
                    if (updatedForm == null || updatedForm.isConfirmation) {
                        return@withContext SitesApiResult.Failure(
                            SitesError.PORTAL_CHANGED,
                            "The portal didn't accept the attached file.",
                        )
                    }
                    currentForm = updatedForm
                }
            }
        }

        val outcome = postMultipart(
            form = currentForm,
            option = "removeAttachment",
            text = null,
            textareaName = currentForm.textareaName,
            includeText = false,
            extraQuery = emptyMap(),
            file = null,
            fieldOverrides = mapOf("currentAttachment" to attachmentId),
        )
        val removeHtml = when (outcome) {
            HttpOutcome.SessionExpired -> return@withContext SitesApiResult.Failure(
                SitesError.SESSION_EXPIRED,
                "Your session expired while removing the file. Refresh and try again.",
            )

            HttpOutcome.SessionConflict -> return@withContext SitesApiResult.SessionConflict
            is HttpOutcome.Failure -> return@withContext SitesApiResult.Failure(
                outcome.error,
                outcome.message,
            )

            is HttpOutcome.Success -> outcome
        }
        val removeErrors = SitesParser.parseActionErrors(removeHtml.html)
        if (removeErrors.isNotEmpty()) {
            return@withContext SitesApiResult.Failure(
                SitesError.ACTION_REJECTED,
                removeErrors.joinToString("\n"),
            )
        }
        val workingForm = SitesParser.parseSubmissionForm(
            html = removeHtml.html,
            baseUrl = removeHtml.finalUrl.toString(),
        ) ?: currentForm
        val removedDetail = SitesParser.parseAssignmentDetail(
            html = removeHtml.html,
            baseUrl = removeHtml.finalUrl.toString(),
            sourceUrl = detailUrl,
        )

        // doRemove_attachment only updates the tool session. Saving the draft
        // in the same session is what removes the file from the submission.
        if (!workingForm.isConfirmation) {
            val saveOutcome = postMultipart(
                form = workingForm,
                option = "save",
                text = text,
                textareaName = workingForm.textareaName,
                includeText = workingForm.hasTextarea,
                extraQuery = emptyMap(),
                file = null,
            )
            when (saveOutcome) {
                HttpOutcome.SessionExpired -> return@withContext SitesApiResult.Failure(
                    SitesError.SESSION_EXPIRED,
                    "Your session expired while removing the file. Refresh and try again.",
                )

                HttpOutcome.SessionConflict -> return@withContext SitesApiResult.SessionConflict
                is HttpOutcome.Failure -> return@withContext SitesApiResult.Failure(
                    saveOutcome.error,
                    saveOutcome.message,
                )

                is HttpOutcome.Success -> {
                    val saveErrors = SitesParser.parseActionErrors(saveOutcome.html)
                    if (saveErrors.isNotEmpty()) {
                        val remaining = removedDetail?.submissionAttachments?.size
                            ?: (initialDetail.submissionAttachments.size - 1 + files.size)
                        val message = if (
                            remaining <= 0 &&
                            saveErrors.any { it.contains("at least one", ignoreCase = true) }
                        ) {
                            "AUMS requires at least one file on this assignment, so the last attachment can't be removed. Add another file first."
                        } else {
                            saveErrors.joinToString("\n")
                        }
                        return@withContext SitesApiResult.Failure(
                            SitesError.ACTION_REJECTED,
                            message,
                        )
                    }
                    val savedDetail = SitesParser.parseAssignmentDetail(
                        html = saveOutcome.html,
                        baseUrl = saveOutcome.finalUrl.toString(),
                        sourceUrl = detailUrl,
                    )
                    val refreshed = refreshAfterMutation(detailUrl)
                    val result = refreshed ?: savedDetail ?: removedDetail ?: fallbackRemoved(
                        detail = initialDetail,
                        attachmentId = attachmentId,
                        text = text,
                    )
                    return@withContext if (result.stillHasAttachment(attachmentId)) {
                        SitesApiResult.Failure(
                            SitesError.ACTION_REJECTED,
                            "AUMS didn't remove that attachment. Refresh and try again.",
                        )
                    } else {
                        SitesApiResult.Success(result)
                    }
                }
            }
        }

        val refreshed = refreshAfterMutation(detailUrl)
        val result = refreshed ?: removedDetail?.copy(
            submissionAttachments = removedDetail.submissionAttachments.filterNot { attachment ->
                attachment.removeId == attachmentId
            },
        ) ?: fallbackRemoved(
            detail = initialDetail,
            attachmentId = attachmentId,
            text = text,
        )
        return@withContext if (result.stillHasAttachment(attachmentId)) {
            SitesApiResult.Failure(
                SitesError.ACTION_REJECTED,
                "AUMS didn't remove that attachment. Refresh and try again.",
            )
        } else {
            SitesApiResult.Success(result)
        }
    }

    private fun AssignmentDetail.stillHasAttachment(attachmentId: String): Boolean =
        submissionAttachments.any { attachment -> attachment.removeId == attachmentId }

    private fun fallbackRemoved(
        detail: AssignmentDetail,
        attachmentId: String,
        text: String,
    ): AssignmentDetail = detail.copy(
        status = "Draft - In progress",
        submissionAttachments = detail.submissionAttachments.filterNot { attachment ->
            attachment.removeId == attachmentId
        },
        submissionText = if (detail.allowTextSubmission) text else detail.submissionText,
    )

    suspend fun download(url: String): SitesApiResult<SiteBinary> = withContext(Dispatchers.IO) {
        val requestUrl = url.toHttpUrlOrNull()
            ?: return@withContext SitesApiResult.Failure(SitesError.PORTAL_CHANGED)
        when (val portal = ensurePortal()) {
            HttpOutcome.SessionExpired -> return@withContext SitesApiResult.SessionExpired
            HttpOutcome.SessionConflict -> return@withContext SitesApiResult.SessionConflict
            is HttpOutcome.Failure -> return@withContext SitesApiResult.Failure(
                portal.error,
                portal.message,
            )

            is HttpOutcome.Success -> Unit
        }

        try {
            httpClientProvider().newCall(get(requestUrl)).await().use { response ->
                val finalUrl = response.request.url
                if (PortalEndpoints.isCasLoginUrl(finalUrl)) {
                    return@withContext SitesApiResult.SessionExpired
                }
                if (!response.isSuccessful) {
                    return@withContext SitesApiResult.Failure(
                        if (response.code in setOf(403, 404)) SitesError.NOT_FOUND else SitesError.UNKNOWN,
                    )
                }
                val contentType = response.header("Content-Type")
                    ?: response.body.contentType()?.toString()
                val mime = contentType?.substringBefore(';')?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: "application/octet-stream"
                val bytes = response.body.bytes()
                if (bytes.size > MAX_BINARY_BYTES) {
                    return@withContext SitesApiResult.Failure(
                        SitesError.UNKNOWN,
                        "This file is too large to open inside the app.",
                    )
                }
                if (mime.contains("html", ignoreCase = true)) {
                    val text = bytes.toString(StandardCharsets.UTF_8)
                    if (CasLoginParser.hasSessionConflict(text)) {
                        return@withContext SitesApiResult.SessionConflict
                    }
                    if (CasLoginParser.hasLoginForm(text)) {
                        return@withContext SitesApiResult.SessionExpired
                    }
                }
                val dispositionName = response.header("Content-Disposition")
                    ?.let(::filenameFromDisposition)
                val urlName = finalUrl.pathSegments.lastOrNull()
                    ?.takeIf { it.isNotBlank() }
                val name = dispositionName ?: urlName ?: "download"
                SitesApiResult.Success(
                    SiteBinary(
                        name = name,
                        mimeType = mime,
                        bytes = bytes,
                    ),
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            SitesApiResult.Failure(SitesError.NETWORK)
        } catch (_: Exception) {
            SitesApiResult.Failure(SitesError.UNKNOWN)
        }
    }

    private suspend fun mutateAssignment(
        detailUrl: String,
        text: String,
        files: List<SiteUploadFile>,
        finalize: Boolean,
    ): SitesApiResult<AssignmentDetail> {
        // These calls happen before anything is changed on the server, so a
        // stale session can safely be renewed and the whole action retried.
        when (val portal = ensurePortal()) {
            is HttpOutcome.Success -> Unit
            HttpOutcome.SessionExpired -> return SitesApiResult.SessionExpired
            HttpOutcome.SessionConflict -> return SitesApiResult.SessionConflict
            is HttpOutcome.Failure -> return SitesApiResult.Failure(portal.error, portal.message)
        }

        val initialDetail = when (val loaded = loadDetail(detailUrl)) {
            is DetailLoad.Loaded -> loaded.detail
            DetailLoad.SessionExpired -> return SitesApiResult.SessionExpired
            DetailLoad.SessionConflict -> return SitesApiResult.SessionConflict
            is DetailLoad.Failed -> return SitesApiResult.Failure(loaded.error, loaded.message)
        }
        var currentForm = initialDetail.submissionForm
            ?: return SitesApiResult.Failure(
                SitesError.ACTION_REJECTED,
                "Submission isn't available for this assignment.",
            )
        var latestDetail = initialDetail

        // Upload any newly chosen files into the current tool session first.
        for (file in files) {
            val uploadOutcome = postMultipart(
                form = currentForm,
                option = "cancel",
                text = null,
                textareaName = currentForm.textareaName,
                includeText = false,
                extraQuery = mapOf(
                    "sakai_action" to "doAttachUpload",
                    "panel" to "Main",
                ),
                file = file,
            )
            when (uploadOutcome) {
                HttpOutcome.SessionExpired -> return SitesApiResult.Failure(
                    SitesError.SESSION_EXPIRED,
                    "Your session expired during upload. Refresh and try again.",
                )

                HttpOutcome.SessionConflict -> return SitesApiResult.SessionConflict
                is HttpOutcome.Failure -> return SitesApiResult.Failure(
                    uploadOutcome.error,
                    uploadOutcome.message,
                )

                is HttpOutcome.Success -> {
                    val errors = SitesParser.parseActionErrors(uploadOutcome.html)
                    if (errors.isNotEmpty()) {
                        return SitesApiResult.Failure(
                            SitesError.ACTION_REJECTED,
                            errors.joinToString("\n"),
                        )
                    }
                    val updatedForm = SitesParser.parseSubmissionForm(
                        html = uploadOutcome.html,
                        baseUrl = uploadOutcome.finalUrl.toString(),
                    )
                    if (updatedForm == null || updatedForm.isConfirmation) {
                        return SitesApiResult.Failure(
                            SitesError.PORTAL_CHANGED,
                            "The portal didn't accept the attached file.",
                        )
                    }
                    currentForm = updatedForm
                    SitesParser.parseAssignmentDetail(
                        html = uploadOutcome.html,
                        baseUrl = uploadOutcome.finalUrl.toString(),
                        sourceUrl = detailUrl,
                    )?.let { latestDetail = it }
                }
            }
        }

        if (!finalize) {
            val saveOutcome = postMultipart(
                form = currentForm,
                option = "save",
                text = text,
                textareaName = currentForm.textareaName,
                includeText = currentForm.hasTextarea,
                extraQuery = emptyMap(),
                file = null,
            )
            when (saveOutcome) {
                HttpOutcome.SessionExpired -> return SitesApiResult.Failure(
                    SitesError.SESSION_EXPIRED,
                    "Your session expired while saving the draft. Refresh and try again.",
                )

                HttpOutcome.SessionConflict -> return SitesApiResult.SessionConflict
                is HttpOutcome.Failure -> return SitesApiResult.Failure(
                    saveOutcome.error,
                    saveOutcome.message,
                )

                is HttpOutcome.Success -> {
                    val errors = SitesParser.parseActionErrors(saveOutcome.html)
                    if (errors.isNotEmpty()) {
                        return SitesApiResult.Failure(
                            SitesError.ACTION_REJECTED,
                            errors.joinToString("\n"),
                        )
                    }
                    val refreshed = refreshAfterMutation(detailUrl)
                    return SitesApiResult.Success(
                        refreshed ?: fallbackAfterMutation(
                            detail = latestDetail,
                            finalize = false,
                            text = text,
                        ),
                    )
                }
            }
        }

        // Final submission mirrors the portal: first ask for the confirmation
        // screen (which also saves the draft server-side), then post it.
        val confirmOutcome = postMultipart(
            form = currentForm,
            option = "confirm",
            text = text,
            textareaName = currentForm.textareaName,
            includeText = currentForm.hasTextarea,
            extraQuery = emptyMap(),
            file = null,
        )
        val confirmHtml = when (confirmOutcome) {
            HttpOutcome.SessionExpired -> return SitesApiResult.Failure(
                SitesError.SESSION_EXPIRED,
                "Your session expired before final submission. Refresh and try again.",
            )

            HttpOutcome.SessionConflict -> return SitesApiResult.SessionConflict
            is HttpOutcome.Failure -> return SitesApiResult.Failure(
                confirmOutcome.error,
                confirmOutcome.message,
            )

            is HttpOutcome.Success -> confirmOutcome
        }
        val confirmErrors = SitesParser.parseActionErrors(confirmHtml.html)
        if (confirmErrors.isNotEmpty()) {
            return SitesApiResult.Failure(
                SitesError.ACTION_REJECTED,
                confirmErrors.joinToString("\n"),
            )
        }
        val confirmationForm = SitesParser.parseSubmissionForm(
            html = confirmHtml.html,
            baseUrl = confirmHtml.finalUrl.toString(),
        )
        if (confirmationForm == null || !confirmationForm.isConfirmation) {
            return SitesApiResult.Failure(
                SitesError.PORTAL_CHANGED,
                "The portal didn't show the submission confirmation. Your draft was saved.",
            )
        }

        val postOutcome = postFormUrlEncoded(
            form = confirmationForm,
            option = "post",
        )
        when (postOutcome) {
            HttpOutcome.SessionExpired -> return SitesApiResult.Failure(
                SitesError.SESSION_EXPIRED,
                "Your session expired before final submission. Refresh and try again.",
            )

            HttpOutcome.SessionConflict -> return SitesApiResult.SessionConflict
            is HttpOutcome.Failure -> return SitesApiResult.Failure(
                postOutcome.error,
                postOutcome.message,
            )

            is HttpOutcome.Success -> {
                val postErrors = SitesParser.parseActionErrors(postOutcome.html)
                if (postErrors.isNotEmpty()) {
                    return SitesApiResult.Failure(
                        SitesError.ACTION_REJECTED,
                        postErrors.joinToString("\n"),
                    )
                }
                val refreshed = refreshAfterMutation(detailUrl)
                return SitesApiResult.Success(
                    refreshed ?: fallbackAfterMutation(
                        detail = latestDetail,
                        finalize = true,
                        text = text,
                    ),
                )
            }
        }
    }

    private suspend fun loadDetail(detailUrl: String): DetailLoad {
        val requestUrl = detailUrl.toHttpUrlOrNull()
            ?: return DetailLoad.Failed(SitesError.PORTAL_CHANGED)
        return when (val outcome = executeHtml(get(requestUrl))) {
            is HttpOutcome.Success -> {
                val detail = SitesParser.parseAssignmentDetail(
                    html = outcome.html,
                    baseUrl = outcome.finalUrl.toString(),
                    sourceUrl = detailUrl,
                )
                if (detail == null) {
                    DetailLoad.Failed(SitesError.PORTAL_CHANGED)
                } else {
                    DetailLoad.Loaded(detail)
                }
            }

            HttpOutcome.SessionExpired -> DetailLoad.SessionExpired
            HttpOutcome.SessionConflict -> DetailLoad.SessionConflict
            is HttpOutcome.Failure -> DetailLoad.Failed(outcome.error, outcome.message)
        }
    }

    private suspend fun refreshAfterMutation(detailUrl: String): AssignmentDetail? =
        when (val loaded = loadDetail(detailUrl)) {
            is DetailLoad.Loaded -> loaded.detail
            else -> null
        }

    private fun fallbackAfterMutation(
        detail: AssignmentDetail,
        finalize: Boolean,
        text: String,
    ): AssignmentDetail = detail.copy(
        status = if (finalize) {
            "Submitted"
        } else {
            "Draft - In progress"
        },
        submissionText = if (detail.allowTextSubmission) text else detail.submissionText,
        submissionAttachments = detail.submissionAttachments,
        // The refreshed form could not be loaded, so a stale CSRF/action must
        // not be reused; the UI offers a refresh before another submission.
        canSubmit = false,
        submissionForm = null,
        actionErrors = emptyList(),
    )

    private suspend fun detailFrom(
        outcome: HttpOutcome,
        detailUrl: String,
    ): SitesApiResult<AssignmentDetail> = when (outcome) {
        is HttpOutcome.Success -> {
            val detail = SitesParser.parseAssignmentDetail(
                html = outcome.html,
                baseUrl = outcome.finalUrl.toString(),
                sourceUrl = detailUrl,
            )
            if (detail == null) {
                SitesApiResult.Failure(SitesError.PORTAL_CHANGED)
            } else {
                SitesApiResult.Success(detail)
            }
        }

        HttpOutcome.SessionExpired -> SitesApiResult.SessionExpired
        HttpOutcome.SessionConflict -> SitesApiResult.SessionConflict
        is HttpOutcome.Failure -> SitesApiResult.Failure(outcome.error, outcome.message)
    }

    private suspend fun postMultipart(
        form: SubmissionForm,
        option: String,
        text: String?,
        textareaName: String?,
        includeText: Boolean,
        extraQuery: Map<String, String>,
        file: SiteUploadFile?,
        fieldOverrides: Map<String, String> = emptyMap(),
    ): HttpOutcome {
        val baseUrl = form.actionUrl.toHttpUrlOrNull()
            ?: return HttpOutcome.Failure(SitesError.PORTAL_CHANGED)
        val urlBuilder = baseUrl.newBuilder()
        if (extraQuery.isNotEmpty()) {
            val csrf = form.csrfToken ?: form.fields["sakai_csrf_token"]
            if (!csrf.isNullOrBlank()) {
                urlBuilder.setQueryParameter("sakai_csrf_token", csrf)
            }
            extraQuery.forEach { (name, value) ->
                urlBuilder.setQueryParameter(name, value)
            }
        }

        val fields = linkedMapOf<String, String>().apply {
            putAll(form.fields)
            put("option", option)
            putAll(fieldOverrides)
        }
        val bodyBuilder = MultipartBody.Builder().setType(MultipartBody.FORM)
        fields.forEach { (name, value) ->
            bodyBuilder.addFormDataPart(name, value)
        }
        if (includeText && !textareaName.isNullOrBlank()) {
            bodyBuilder.addFormDataPart(textareaName, text.orEmpty())
        }
        if (file != null) {
            val mediaType = file.mimeType
                ?.takeIf { it.isNotBlank() }
                ?.toMediaTypeOrNull()
                ?: "application/octet-stream".toMediaType()
            bodyBuilder.addFormDataPart(
                "upload",
                file.name,
                file.bytes.toRequestBody(mediaType),
            )
        }
        val request = Request.Builder()
            .url(urlBuilder.build())
            .post(bodyBuilder.build())
            .build()
        return executeHtml(request)
    }

    private suspend fun postFormUrlEncoded(
        form: SubmissionForm,
        option: String,
    ): HttpOutcome {
        val url = form.actionUrl.toHttpUrlOrNull()
            ?: return HttpOutcome.Failure(SitesError.PORTAL_CHANGED)
        val fields = linkedMapOf<String, String>().apply {
            putAll(form.fields)
            put("option", option)
        }
        val bodyBuilder = FormBody.Builder()
        fields.forEach { (name, value) -> bodyBuilder.add(name, value) }
        val request = Request.Builder()
            .url(url)
            .post(bodyBuilder.build())
            .build()
        return executeHtml(request)
    }

    private suspend fun ensurePortal(): HttpOutcome = executeHtml(get(endpoints.portalLoginUrl))

    private fun get(url: HttpUrl): Request =
        Request.Builder().url(url).get().build()

    private suspend fun executeHtml(request: Request): HttpOutcome {
        return try {
            httpClientProvider().newCall(request).await().use { response ->
                val finalUrl = response.request.url
                val html = response.body.string()

                when {
                    CasLoginParser.hasSessionConflict(html) -> HttpOutcome.SessionConflict
                    PortalEndpoints.isCasLoginUrl(finalUrl) -> HttpOutcome.SessionExpired
                    response.isSuccessful && CasLoginParser.hasLoginForm(html) ->
                        HttpOutcome.SessionExpired

                    !response.isSuccessful -> HttpOutcome.Failure(
                        if (response.code in setOf(403, 404)) SitesError.NOT_FOUND else SitesError.UNKNOWN,
                    )

                    else -> HttpOutcome.Success(html = html, finalUrl = finalUrl)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            HttpOutcome.Failure(SitesError.NETWORK)
        } catch (_: Exception) {
            HttpOutcome.Failure(SitesError.UNKNOWN)
        }
    }

    private fun filenameFromDisposition(disposition: String): String? {
        val star = Regex("filename\\*\\s*=\\s*([^']*)'[^']*'([^;]+)", RegexOption.IGNORE_CASE)
            .find(disposition)
        if (star != null) {
            val charset = star.groupValues[1].ifBlank { StandardCharsets.UTF_8.name() }
            val encoded = star.groupValues[2].trim().trim('"')
            return runCatching {
                URLDecoder.decode(encoded, charset)
            }.getOrNull()?.takeIf { it.isNotBlank() }
        }
        val plain = Regex("filename\\s*=\\s*\"?([^\";]+)\"?", RegexOption.IGNORE_CASE)
            .find(disposition)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        return plain
    }

    private sealed interface HttpOutcome {
        data class Success(val html: String, val finalUrl: HttpUrl) : HttpOutcome
        data object SessionExpired : HttpOutcome
        data object SessionConflict : HttpOutcome
        data class Failure(
            val error: SitesError,
            val message: String? = null,
        ) : HttpOutcome
    }

    private sealed interface DetailLoad {
        data class Loaded(val detail: AssignmentDetail) : DetailLoad
        data object SessionExpired : DetailLoad
        data object SessionConflict : DetailLoad
        data class Failed(
            val error: SitesError,
            val message: String? = null,
        ) : DetailLoad
    }

    private companion object {
        const val MAX_BINARY_BYTES = 50 * 1024 * 1024
    }
}

private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(
        object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) {
                    continuation.resumeWithException(e)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                if (continuation.isActive) {
                    continuation.resume(response)
                } else {
                    response.close()
                }
            }
        },
    )
}
