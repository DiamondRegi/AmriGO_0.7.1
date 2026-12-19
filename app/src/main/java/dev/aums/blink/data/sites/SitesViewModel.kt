package dev.aums.blink.data.sites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SiteSection {
    RESOURCES,
    ASSIGNMENTS,
}

data class PendingSiteFile(
    val id: String,
    val name: String,
    val mimeType: String?,
    val bytes: ByteArray,
)

data class SiteFileOpenRequest(
    val id: Long,
    val path: String,
    val mimeType: String,
    val name: String,
)

data class SitesUiState(
    val terms: List<SiteTerm> = emptyList(),
    val isLoadingSites: Boolean = true,
    val sitesError: SitesError? = null,
    val sitesErrorMessage: String? = null,
    val selectedSite: CourseSite? = null,
    val siteTools: SiteToolLinks? = null,
    val isLoadingTools: Boolean = false,
    val toolsError: SitesError? = null,
    val toolsErrorMessage: String? = null,
    val section: SiteSection = SiteSection.ASSIGNMENTS,
    val resourcePath: String = "",
    val resourceUrl: String = "",
    val resourceDirectory: ResourceDirectory? = null,
    val isLoadingResources: Boolean = false,
    val resourceError: SitesError? = null,
    val resourceErrorMessage: String? = null,
    val assignments: List<AssignmentSummary>? = null,
    val isLoadingAssignments: Boolean = false,
    val assignmentsError: SitesError? = null,
    val assignmentsErrorMessage: String? = null,
    val selectedAssignmentUrl: String? = null,
    val assignmentDetail: AssignmentDetail? = null,
    val isLoadingAssignment: Boolean = false,
    val assignmentError: SitesError? = null,
    val assignmentErrorMessage: String? = null,
    val draftText: String = "",
    val pendingFiles: List<PendingSiteFile> = emptyList(),
    val isSubmitting: Boolean = false,
    val isRemovingAttachmentId: String? = null,
    val submitArmed: Boolean = false,
    val submissionNotice: String? = null,
    val submissionError: String? = null,
    val isDownloadingUrl: String? = null,
    val fileError: String? = null,
    val fileToOpen: SiteFileOpenRequest? = null,
)

fun sitesErrorMessage(error: SitesError, detail: String? = null): String =
    detail?.takeIf { it.isNotBlank() } ?: when (error) {
        SitesError.NETWORK ->
            "Couldn't reach AUMS. Check your connection and try again."

        SitesError.PORTAL_CHANGED ->
            "AUMS returned a page this app doesn't recognise yet. Try again in a moment."

        SitesError.SESSION_EXPIRED ->
            "Your session expired. Sign in again to continue."

        SitesError.SESSION_CONFLICT ->
            "AUMS reported an active session on another device. Sign in again."

        SitesError.NOT_FOUND -> "This item is no longer available on AUMS."
        SitesError.ACTION_REJECTED -> "AUMS rejected the request."
        SitesError.UNKNOWN -> "Something went wrong. Try again."
    }

/**
 * Sites state holder: cache-first course sites, resource folders, assignment
 * lists/details, and the two-tap Submit flow (first save draft, second submit).
 * Downloads and picked files are staged in [SiteFileStore] so the UI can open
 * them with device viewers through a FileProvider.
 */
class SitesViewModel(
    private val repository: SitesRepository,
    private val fileStore: SiteFileStore,
) : ViewModel() {

    private val _state = MutableStateFlow(SitesUiState())
    val state: StateFlow<SitesUiState> = _state.asStateFlow()

    private var sitesJob: Job? = null
    private var siteJob: Job? = null
    private var resourcesJob: Job? = null
    private var assignmentsJob: Job? = null
    private var detailJob: Job? = null
    private var submitJob: Job? = null
    private var removeJob: Job? = null
    private var fileJob: Job? = null

    private val folderStack = ArrayDeque<Pair<String, String>>()
    private var nextPendingId = 0L
    private var nextOpenId = 0L
    private var started = false

    // --- Sites list ---------------------------------------------------------

    /** Loads sites the first time the Sites tab is opened, not during app startup. */
    fun ensureLoaded() {
        if (started) return
        started = true
        loadSites(loadCache = true)
    }

    fun refreshSites() {
        started = true
        _state.update {
            it.copy(
                isLoadingSites = true,
                sitesError = null,
                sitesErrorMessage = null,
            )
        }
        loadSites(loadCache = false)
    }

    private fun loadSites(loadCache: Boolean) {
        sitesJob?.cancel()
        sitesJob = viewModelScope.launch {
            if (loadCache) {
                val cached = repository.cachedTerms()
                if (cached.isNotEmpty()) {
                    _state.update {
                        it.copy(
                            terms = cached,
                            isLoadingSites = true,
                            sitesError = null,
                            sitesErrorMessage = null,
                        )
                    }
                }
            }
            try {
                when (val result = repository.syncTerms()) {
                    is SitesSyncResult.Success -> {
                        _state.update {
                            it.copy(
                                terms = result.value,
                                isLoadingSites = false,
                                sitesError = null,
                                sitesErrorMessage = null,
                            )
                        }
                    }

                    is SitesSyncResult.Failure -> {
                        _state.update {
                            it.copy(
                                isLoadingSites = false,
                                sitesError = result.error,
                                sitesErrorMessage = result.message,
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update {
                    it.copy(isLoadingSites = false, sitesError = SitesError.UNKNOWN)
                }
            }
        }
    }

    // --- Site detail --------------------------------------------------------

    fun openSite(siteId: String) {
        val site = _state.value.terms
            .asSequence()
            .flatMap { term -> term.sites.asSequence() }
            .firstOrNull { candidate -> candidate.id == siteId }
            ?: return

        cancelSiteJobs()
        folderStack.clear()
        val rootUrl = SitesEndpoints.resourceGroupUrl(site.id).toString()
        _state.update { current ->
            SitesUiState(
                terms = current.terms,
                isLoadingSites = false,
                sitesError = current.sitesError,
                sitesErrorMessage = current.sitesErrorMessage,
                selectedSite = site,
                isLoadingTools = true,
                section = SiteSection.ASSIGNMENTS,
                resourcePath = "",
                resourceUrl = rootUrl,
            )
        }
        // Opening a course starts on Assignments; Resources loads on demand
        // when the student switches to it. Assignments begin as soon as the
        // cached or live tool link is available.
        startSiteToolsSync(site.id, loadCachedFirst = true)
    }

    fun refreshSite() {
        val state = _state.value
        val site = state.selectedSite ?: return
        if (state.isSubmitting) return
        _state.update {
            it.copy(
                isLoadingTools = true,
                toolsError = null,
                toolsErrorMessage = null,
            )
        }
        ensureSectionLoad(site.id, state.siteTools, state.section, force = true)
        startSiteToolsSync(site.id, loadCachedFirst = false)
    }

    private fun startSiteToolsSync(siteId: String, loadCachedFirst: Boolean) {
        siteJob?.cancel()
        siteJob = viewModelScope.launch {
            val cachedTools = if (loadCachedFirst) repository.cachedTools(siteId) else null
            if (cachedTools != null && isActiveSite(siteId)) {
                _state.update {
                    it.copy(
                        siteTools = cachedTools,
                        toolsError = null,
                        toolsErrorMessage = null,
                    )
                }
                ensureSectionLoad(
                    siteId = siteId,
                    tools = cachedTools,
                    section = _state.value.section,
                    force = false,
                )
            }

            val result = try {
                repository.syncTools(siteId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                SitesSyncResult.Failure(SitesError.UNKNOWN)
            }
            if (!isActiveSite(siteId)) return@launch

            when (result) {
                is SitesSyncResult.Success -> {
                    val tools = result.value
                    _state.update {
                        it.copy(
                            siteTools = tools,
                            isLoadingTools = false,
                            toolsError = null,
                            toolsErrorMessage = null,
                        )
                    }
                    ensureSectionLoad(
                        siteId = siteId,
                        tools = tools,
                        section = _state.value.section,
                        force = false,
                    )
                }

                is SitesSyncResult.Failure -> {
                    val fallbackTools = cachedTools ?: _state.value.siteTools
                    _state.update {
                        it.copy(
                            isLoadingTools = false,
                            toolsError = result.error,
                            toolsErrorMessage = result.message,
                        )
                    }
                    if (fallbackTools != null) {
                        ensureSectionLoad(
                            siteId = siteId,
                            tools = fallbackTools,
                            section = _state.value.section,
                            force = false,
                        )
                    } else {
                        _state.update {
                            it.copy(
                                isLoadingResources = false,
                                isLoadingAssignments = false,
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * Starts the selected section only when its tool link is known. Existing
     * in-flight or cached content is kept unless [force] requests a refresh.
     */
    private fun ensureSectionLoad(
        siteId: String,
        tools: SiteToolLinks?,
        section: SiteSection,
        force: Boolean,
    ) {
        if (!isActiveSite(siteId)) return
        val current = _state.value
        when (section) {
            SiteSection.RESOURCES -> {
                if (tools != null && tools.resourcesUrl == null) {
                    if (current.section == section) {
                        _state.update { it.copy(isLoadingResources = false) }
                    }
                    return
                }
                if (!force && (current.isLoadingResources || current.resourceDirectory != null)) {
                    return
                }
                val url = current.resourceUrl.ifBlank {
                    SitesEndpoints.resourceGroupUrl(siteId).toString()
                }
                startResourcesLoad(
                    siteId = siteId,
                    path = current.resourcePath,
                    url = url,
                    useCache = !force,
                )
            }

            SiteSection.ASSIGNMENTS -> {
                val assignmentsUrl = tools?.assignmentsUrl
                if (assignmentsUrl == null) {
                    if (tools != null && current.section == section) {
                        _state.update { it.copy(isLoadingAssignments = false) }
                    }
                    return
                }
                if (!force && (current.isLoadingAssignments || current.assignments != null)) {
                    return
                }
                startAssignmentsLoad(siteId, assignmentsUrl, useCache = !force)
            }
        }
    }

    fun selectSection(section: SiteSection) {
        val state = _state.value
        val site = state.selectedSite ?: return
        if (state.section == section) return
        _state.update {
            it.copy(
                section = section,
                resourceError = if (section == SiteSection.RESOURCES) null else it.resourceError,
                resourceErrorMessage =
                    if (section == SiteSection.RESOURCES) null else it.resourceErrorMessage,
                assignmentsError =
                    if (section == SiteSection.ASSIGNMENTS) null else it.assignmentsError,
                assignmentsErrorMessage =
                    if (section == SiteSection.ASSIGNMENTS) null else it.assignmentsErrorMessage,
            )
        }
        val tools = state.siteTools
        if (tools != null) {
            ensureSectionLoad(site.id, tools, section, force = false)
        } else if (!state.isLoadingTools) {
            refreshSite()
        }
    }

    fun refreshSiteSection() {
        val state = _state.value
        val site = state.selectedSite ?: return
        if (state.isSubmitting) return
        val tools = state.siteTools
        if (tools == null) {
            refreshSite()
            return
        }
        when (state.section) {
            SiteSection.RESOURCES -> {
                if (tools.resourcesUrl != null) {
                    val url = state.resourceUrl.ifBlank {
                        SitesEndpoints.resourceGroupUrl(site.id).toString()
                    }
                    startResourcesLoad(site.id, state.resourcePath, url, useCache = false)
                }
            }

            SiteSection.ASSIGNMENTS -> {
                tools.assignmentsUrl?.let { url ->
                    startAssignmentsLoad(site.id, url, useCache = false)
                }
            }
        }
    }

    // --- Resources ----------------------------------------------------------

    private fun startResourcesLoad(
        siteId: String,
        path: String,
        url: String,
        useCache: Boolean,
    ) {
        resourcesJob?.cancel()
        if (path.isEmpty()) folderStack.clear()
        _state.update {
            if (it.selectedSite?.id == siteId && it.resourcePath == path) {
                it.copy(
                    resourceUrl = url,
                    isLoadingResources = true,
                    resourceError = null,
                    resourceErrorMessage = null,
                )
            } else {
                it
            }
        }
        resourcesJob = viewModelScope.launch {
            try {
                if (useCache) {
                    val cached = repository.cachedResourceDirectory(siteId, path)
                    if (cached != null && isActiveResource(siteId, path)) {
                        _state.update {
                            it.copy(
                                resourceDirectory = cached,
                                resourceUrl = cached.url,
                            )
                        }
                    }
                }
                when (val result = repository.syncResourceDirectory(siteId, path, url)) {
                    is SitesSyncResult.Success -> {
                        if (isActiveResource(siteId, path)) {
                            _state.update {
                                it.copy(
                                    resourceDirectory = result.value,
                                    resourceUrl = result.value.url,
                                    isLoadingResources = false,
                                    resourceError = null,
                                    resourceErrorMessage = null,
                                )
                            }
                        }
                    }

                    is SitesSyncResult.Failure -> {
                        if (isActiveResource(siteId, path)) {
                            _state.update {
                                it.copy(
                                    isLoadingResources = false,
                                    resourceError = result.error,
                                    resourceErrorMessage = result.message,
                                )
                            }
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (isActiveResource(siteId, path)) {
                    _state.update {
                        it.copy(
                            isLoadingResources = false,
                            resourceError = SitesError.UNKNOWN,
                        )
                    }
                }
            }
        }
    }

    fun openFolder(entry: ResourceEntry) {
        if (!entry.isFolder) return
        val state = _state.value
        val siteId = state.selectedSite?.id ?: return
        val folderPath = entry.relativePath.ifBlank { entry.name }
        folderStack.addLast(state.resourcePath to state.resourceUrl)
        _state.update {
            it.copy(
                resourcePath = folderPath,
                resourceUrl = entry.url,
                resourceDirectory = null,
                isLoadingResources = true,
                resourceError = null,
                resourceErrorMessage = null,
            )
        }
        startResourcesLoad(siteId, folderPath, entry.url, useCache = true)
    }

    fun navigateResourceUp() {
        val state = _state.value
        val siteId = state.selectedSite?.id ?: return
        if (state.resourcePath.isEmpty()) return
        val (parentPath, parentUrl) = if (folderStack.isNotEmpty()) {
            folderStack.removeLast()
        } else {
            val parent = state.resourcePath.substringBeforeLast('/', "")
            parent to if (parent.isEmpty()) {
                SitesEndpoints.resourceGroupUrl(siteId).toString()
            } else {
                state.resourceUrl.substringBeforeLast('/', "") + "/"
            }
        }
        _state.update {
            it.copy(
                resourcePath = parentPath,
                resourceUrl = parentUrl,
                resourceDirectory = null,
                isLoadingResources = true,
                resourceError = null,
                resourceErrorMessage = null,
            )
        }
        startResourcesLoad(siteId, parentPath, parentUrl, useCache = true)
    }

    // --- Assignments list ---------------------------------------------------

    private fun startAssignmentsLoad(
        siteId: String,
        toolUrl: String,
        useCache: Boolean,
    ) {
        assignmentsJob?.cancel()
        if (isActiveSite(siteId)) {
            _state.update {
                it.copy(
                    isLoadingAssignments = true,
                    assignmentsError = null,
                    assignmentsErrorMessage = null,
                )
            }
        }
        assignmentsJob = viewModelScope.launch {
            try {
                if (useCache) {
                    val cached = repository.cachedAssignments(siteId)
                    if (cached != null && isActiveSite(siteId)) {
                        _state.update { it.copy(assignments = cached) }
                    }
                }
                when (val result = repository.syncAssignments(siteId, toolUrl)) {
                    is SitesSyncResult.Success -> {
                        if (isActiveSite(siteId)) {
                            _state.update {
                                it.copy(
                                    assignments = result.value,
                                    isLoadingAssignments = false,
                                    assignmentsError = null,
                                    assignmentsErrorMessage = null,
                                )
                            }
                        }
                    }

                    is SitesSyncResult.Failure -> {
                        if (isActiveSite(siteId)) {
                            _state.update {
                                it.copy(
                                    isLoadingAssignments = false,
                                    assignmentsError = result.error,
                                    assignmentsErrorMessage = result.message,
                                )
                            }
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (isActiveSite(siteId)) {
                    _state.update {
                        it.copy(
                            isLoadingAssignments = false,
                            assignmentsError = SitesError.UNKNOWN,
                        )
                    }
                }
            }
        }
    }

    // --- Assignment detail & submission ------------------------------------

    fun openAssignment(detailUrl: String) {
        detailJob?.cancel()
        submitJob?.cancel()
        removeJob?.cancel()
        _state.update {
            it.copy(
                selectedAssignmentUrl = detailUrl,
                assignmentDetail = null,
                isLoadingAssignment = true,
                assignmentError = null,
                assignmentErrorMessage = null,
                draftText = "",
                pendingFiles = emptyList(),
                isSubmitting = false,
                isRemovingAttachmentId = null,
                submitArmed = false,
                submissionNotice = null,
                submissionError = null,
            )
        }
        loadAssignmentDetail(detailUrl, loadCache = true)
    }

    fun refreshAssignment() {
        val state = _state.value
        val detailUrl = state.selectedAssignmentUrl ?: return
        if (state.isSubmitting || state.isRemovingAttachmentId != null) return
        _state.update {
            it.copy(
                isLoadingAssignment = true,
                assignmentError = null,
                assignmentErrorMessage = null,
                submissionError = null,
            )
        }
        loadAssignmentDetail(detailUrl, loadCache = false)
    }

    private fun loadAssignmentDetail(detailUrl: String, loadCache: Boolean) {
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            try {
                if (loadCache) {
                    val cached = repository.cachedAssignmentDetail(detailUrl)
                    if (cached != null && _state.value.selectedAssignmentUrl == detailUrl) {
                        _state.update {
                            it.copy(
                                assignmentDetail = cached,
                                draftText = if (it.draftText.isBlank()) {
                                    cached.submissionText
                                } else {
                                    it.draftText
                                },
                            )
                        }
                    }
                }
                when (val result = repository.syncAssignmentDetail(detailUrl)) {
                    is SitesSyncResult.Success -> {
                        if (_state.value.selectedAssignmentUrl != detailUrl) return@launch
                        val updated = result.value
                        _state.update { current ->
                            val previous = current.assignmentDetail?.submissionText.orEmpty()
                            val keepTyped = current.draftText.isNotBlank() &&
                                current.draftText != previous
                            current.copy(
                                assignmentDetail = updated,
                                draftText = if (keepTyped) {
                                    current.draftText
                                } else {
                                    updated.submissionText
                                },
                                isLoadingAssignment = false,
                                assignmentError = null,
                                assignmentErrorMessage = null,
                            )
                        }
                    }

                    is SitesSyncResult.Failure -> {
                        if (_state.value.selectedAssignmentUrl != detailUrl) return@launch
                        _state.update {
                            it.copy(
                                isLoadingAssignment = false,
                                assignmentError = result.error,
                                assignmentErrorMessage = result.message,
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (_state.value.selectedAssignmentUrl == detailUrl) {
                    _state.update {
                        it.copy(
                            isLoadingAssignment = false,
                            assignmentError = SitesError.UNKNOWN,
                        )
                    }
                }
            }
        }
    }

    fun closeAssignment() {
        if (_state.value.isSubmitting || _state.value.isRemovingAttachmentId != null) return
        detailJob?.cancel()
        submitJob?.cancel()
        removeJob?.cancel()
        _state.update {
            it.copy(
                selectedAssignmentUrl = null,
                assignmentDetail = null,
                isLoadingAssignment = false,
                assignmentError = null,
                assignmentErrorMessage = null,
                draftText = "",
                pendingFiles = emptyList(),
                isRemovingAttachmentId = null,
                submitArmed = false,
                submissionNotice = null,
                submissionError = null,
            )
        }
    }

    fun updateDraftText(text: String) {
        if (_state.value.isSubmitting) return
        _state.update {
            it.copy(
                draftText = text,
                submitArmed = false,
                submissionNotice = null,
                submissionError = null,
            )
        }
    }

    fun addPendingFile(name: String, mimeType: String?, bytes: ByteArray) {
        if (_state.value.isSubmitting) return
        val pending = PendingSiteFile(
            id = "file-${++nextPendingId}",
            name = name,
            mimeType = mimeType,
            bytes = bytes,
        )
        _state.update {
            it.copy(
                pendingFiles = it.pendingFiles + pending,
                submitArmed = false,
                submissionNotice = null,
                submissionError = null,
                fileError = null,
            )
        }
    }

    fun removePendingFile(id: String) {
        if (_state.value.isSubmitting) return
        _state.update {
            it.copy(
                pendingFiles = it.pendingFiles.filterNot { file -> file.id == id },
                submitArmed = false,
                submissionNotice = null,
                fileError = null,
            )
        }
    }

    fun submitStep() {
        val state = _state.value
        val detailUrl = state.selectedAssignmentUrl ?: return
        val detail = state.assignmentDetail ?: return
        if (state.isSubmitting || state.isRemovingAttachmentId != null) return
        if (detail.submissionForm == null) return
        val siteId = state.selectedSite?.id ?: return
        val tools = state.siteTools
        val finalize = state.submitArmed
        val text = state.draftText
        val pendingFiles = state.pendingFiles
        val uploadFiles = pendingFiles.map { file ->
            SiteUploadFile(name = file.name, mimeType = file.mimeType, bytes = file.bytes)
        }

        submitJob?.cancel()
        _state.update {
            it.copy(
                isSubmitting = true,
                submissionError = null,
                submissionNotice = null,
            )
        }
        submitJob = viewModelScope.launch {
            try {
                val result = if (finalize) {
                    repository.submitFinal(detailUrl, text, uploadFiles)
                } else {
                    repository.saveDraft(detailUrl, text, uploadFiles)
                }
                if (_state.value.selectedAssignmentUrl != detailUrl) return@launch
                when (result) {
                    is SitesSyncResult.Success -> {
                        val updated = result.value
                        val nextText = if (updated.allowTextSubmission) {
                            updated.submissionText.ifBlank { text }
                        } else {
                            ""
                        }
                        val canContinue = updated.canSubmit && updated.submissionForm != null
                        val armed = !finalize && canContinue
                        val notice = when {
                            finalize -> "Assignment submitted."
                            canContinue ->
                                "Draft saved. Review your work, then tap Submit again to finalize."

                            else -> "Draft saved. Refresh the assignment to continue."
                        }
                        _state.update {
                            it.copy(
                                assignmentDetail = updated,
                                draftText = nextText,
                                pendingFiles = emptyList(),
                                isSubmitting = false,
                                submitArmed = armed,
                                submissionNotice = notice,
                                submissionError = null,
                            )
                        }
                        refreshAssignmentsAfterMutation(siteId, tools)
                    }

                    is SitesSyncResult.Failure -> {
                        _state.update {
                            it.copy(
                                isSubmitting = false,
                                submissionError = sitesErrorMessage(result.error, result.message),
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (_state.value.selectedAssignmentUrl == detailUrl) {
                    _state.update {
                        it.copy(
                            isSubmitting = false,
                            submissionError = "Something went wrong. Try again.",
                        )
                    }
                }
            }
        }
    }

    fun removeSubmittedAttachment(attachment: SiteAttachment) {
        val state = _state.value
        val detailUrl = state.selectedAssignmentUrl ?: return
        val attachmentId = attachment.removeId?.takeIf { it.isNotBlank() } ?: return
        val siteId = state.selectedSite?.id ?: return
        if (state.isSubmitting || state.isRemovingAttachmentId != null) return
        val text = state.draftText
        val pendingFiles = state.pendingFiles
        val uploadFiles = pendingFiles.map { file ->
            SiteUploadFile(name = file.name, mimeType = file.mimeType, bytes = file.bytes)
        }
        val tools = state.siteTools
        removeJob?.cancel()
        _state.update {
            it.copy(
                isRemovingAttachmentId = attachmentId,
                submitArmed = false,
                submissionNotice = null,
                submissionError = null,
            )
        }
        removeJob = viewModelScope.launch {
            try {
                val result = repository.removeAttachment(detailUrl, attachmentId, text, uploadFiles)
                if (_state.value.selectedAssignmentUrl != detailUrl) return@launch
                when (result) {
                    is SitesSyncResult.Success -> {
                        val updated = result.value
                        _state.update { current ->
                            val previous = current.assignmentDetail?.submissionText.orEmpty()
                            val keepTyped = current.draftText.isNotBlank() &&
                                current.draftText != previous
                            current.copy(
                                assignmentDetail = updated,
                                draftText = if (updated.allowTextSubmission) {
                                    if (keepTyped) current.draftText else updated.submissionText
                                } else {
                                    ""
                                },
                                pendingFiles = emptyList(),
                                isRemovingAttachmentId = null,
                                submitArmed = false,
                                submissionNotice = "Attachment removed.",
                                submissionError = null,
                            )
                        }
                        refreshAssignmentsAfterMutation(siteId, tools)
                    }

                    is SitesSyncResult.Failure -> {
                        _state.update {
                            it.copy(
                                isRemovingAttachmentId = null,
                                submissionError = sitesErrorMessage(result.error, result.message),
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (_state.value.selectedAssignmentUrl == detailUrl) {
                    _state.update {
                        it.copy(
                            isRemovingAttachmentId = null,
                            submissionError = "Something went wrong. Try again.",
                        )
                    }
                }
            }
        }
    }

    private fun refreshAssignmentsAfterMutation(
        siteId: String,
        tools: SiteToolLinks?,
    ) {
        val url = tools?.assignmentsUrl ?: return
        assignmentsJob?.cancel()
        assignmentsJob = viewModelScope.launch {
            val result = try {
                repository.syncAssignments(siteId, url)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            if (result is SitesSyncResult.Success && isActiveSite(siteId)) {
                _state.update {
                    it.copy(
                        assignments = result.value,
                        assignmentsError = null,
                        assignmentsErrorMessage = null,
                    )
                }
            }
        }
    }

    // --- Navigation back ----------------------------------------------------

    fun closeSite() {
        if (_state.value.isSubmitting) return
        cancelSiteJobs()
        folderStack.clear()
        _state.update { current ->
            SitesUiState(
                terms = current.terms,
                isLoadingSites = false,
                sitesError = current.sitesError,
                sitesErrorMessage = current.sitesErrorMessage,
            )
        }
    }

    /** Clears child navigation while preserving the Sites list, used by Settings > Clear cache. */
    fun onCacheCleared() {
        sitesJob?.cancel()
        cancelSiteJobs()
        fileJob?.cancel()
        folderStack.clear()
        started = false
        _state.value = SitesUiState(isLoadingSites = true)
    }

    // --- File opening -------------------------------------------------------

    fun openFile(url: String) {
        val state = _state.value
        if (state.isDownloadingUrl != null) return
        fileJob?.cancel()
        _state.update { it.copy(isDownloadingUrl = url, fileError = null) }
        fileJob = viewModelScope.launch {
            try {
                when (val result = repository.download(url)) {
                    is SitesSyncResult.Success -> {
                        val binary = result.value
                        val path = fileStore.save(binary.name, binary.bytes)
                        if (path == null) {
                            _state.update {
                                it.copy(
                                    isDownloadingUrl = null,
                                    fileError = "Couldn't save this file on the device.",
                                )
                            }
                        } else {
                            val openId = ++nextOpenId
                            _state.update {
                                it.copy(
                                    isDownloadingUrl = null,
                                    fileToOpen = SiteFileOpenRequest(
                                        id = openId,
                                        path = path,
                                        mimeType = binary.mimeType.ifBlank {
                                            "application/octet-stream"
                                        },
                                        name = binary.name,
                                    ),
                                )
                            }
                        }
                    }

                    is SitesSyncResult.Failure -> {
                        _state.update {
                            it.copy(
                                isDownloadingUrl = null,
                                fileError = sitesErrorMessage(result.error, result.message),
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        isDownloadingUrl = null,
                        fileError = "Couldn't open this file. Try again.",
                    )
                }
            }
        }
    }

    fun openPendingFile(id: String) {
        val file = _state.value.pendingFiles.firstOrNull { it.id == id } ?: return
        if (_state.value.isDownloadingUrl != null) return
        fileJob?.cancel()
        _state.update { it.copy(isDownloadingUrl = "pending:$id", fileError = null) }
        fileJob = viewModelScope.launch {
            try {
                val path = fileStore.save(file.name, file.bytes)
                if (path == null) {
                    _state.update {
                        it.copy(
                            isDownloadingUrl = null,
                            fileError = "Couldn't prepare this file for preview.",
                        )
                    }
                } else {
                    val openId = ++nextOpenId
                    _state.update {
                        it.copy(
                            isDownloadingUrl = null,
                            fileToOpen = SiteFileOpenRequest(
                                id = openId,
                                path = path,
                                mimeType = file.mimeType ?: "application/octet-stream",
                                name = file.name,
                            ),
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        isDownloadingUrl = null,
                        fileError = "Couldn't prepare this file for preview.",
                    )
                }
            }
        }
    }

    fun onFileOpenHandled(requestId: Long, opened: Boolean) {
        val current = _state.value
        if (current.fileToOpen?.id != requestId) return
        _state.update {
            it.copy(
                fileToOpen = null,
                fileError = if (opened) {
                    null
                } else {
                    "No app on this device can open this file."
                },
            )
        }
    }

    fun reportFileError(message: String) {
        _state.update { it.copy(fileError = message) }
    }

    fun dismissFileError() {
        _state.update { it.copy(fileError = null) }
    }

    // --- Helpers ------------------------------------------------------------

    private fun cancelSiteJobs() {
        siteJob?.cancel()
        resourcesJob?.cancel()
        assignmentsJob?.cancel()
        detailJob?.cancel()
        submitJob?.cancel()
        removeJob?.cancel()
    }

    private fun isActiveSite(siteId: String): Boolean =
        _state.value.selectedSite?.id == siteId

    private fun isActiveResource(siteId: String, path: String): Boolean {
        val current = _state.value
        return current.selectedSite?.id == siteId && current.resourcePath == path
    }

    class Factory(
        private val repository: SitesRepository,
        private val fileStore: SiteFileStore,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SitesViewModel::class.java)) {
                return SitesViewModel(repository, fileStore) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
