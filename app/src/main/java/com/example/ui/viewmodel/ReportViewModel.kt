package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.SparePart
import com.example.data.model.SparePartWithdrawalRecord
import com.example.data.model.TechnicianReport
import com.example.data.model.UsedSparePartEntry
import com.example.data.repository.ReportRepository
import com.example.ui.utils.ReportImageExporter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class AppScreen {
    BROWSE,
    CREATE_EDIT,
    DETAIL,
    SPARE_PARTS,
    ANALYTICS
}

data class FilterParams(
    val query: String = "",
    val date: String = "",
    val operator: String = "",
    val machine: String = "",
    val status: String = "ทั้งหมด",
    val sortDesc: Boolean = true
)

class ReportViewModel(application: Application) : AndroidViewModel(application) {
    val repository = ReportRepository(application)

    private val _currentScreen = MutableStateFlow(AppScreen.BROWSE)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _activeReportId = MutableStateFlow<String?>(null)
    val activeReportId: StateFlow<String?> = _activeReportId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _dateFilter = MutableStateFlow("")
    val dateFilter: StateFlow<String> = _dateFilter.asStateFlow()

    private val _operatorFilter = MutableStateFlow("")
    val operatorFilter: StateFlow<String> = _operatorFilter.asStateFlow()

    private val _machineFilter = MutableStateFlow("")
    val machineFilter: StateFlow<String> = _machineFilter.asStateFlow()

    private val _statusFilter = MutableStateFlow("ทั้งหมด")
    val statusFilter: StateFlow<String> = _statusFilter.asStateFlow()

    private val _sortDesc = MutableStateFlow(true)
    val sortDesc: StateFlow<Boolean> = _sortDesc.asStateFlow()

    private val _filterParams = MutableStateFlow(FilterParams())

    private val _sparePartSearchQuery = MutableStateFlow("")
    val sparePartSearchQuery: StateFlow<String> = _sparePartSearchQuery.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _gasUrl = MutableStateFlow(repository.getGasUrl())
    val gasUrl: StateFlow<String> = _gasUrl.asStateFlow()

    val rawReports: StateFlow<List<TechnicianReport>> = repository.allReports
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val rawSpareParts: StateFlow<List<SparePart>> = repository.allSpareParts
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val withdrawalHistory: StateFlow<List<SparePartWithdrawalRecord>> = repository.withdrawalHistory

    val filteredSpareParts: StateFlow<List<SparePart>> = combine(
        rawSpareParts,
        _sparePartSearchQuery
    ) { parts, query ->
        val q = query.trim().lowercase()
        val matched = if (q.isBlank()) {
            parts
        } else {
            parts.filter { p ->
                listOf(p.id, p.name, p.modelNumber, p.unit, p.location).joinToString(" ").lowercase().contains(q)
            }
        }
        // Always ensure low-stock items (quantity < 2) are pinned to the very top of the table
        matched.sortedWith(
            compareBy<SparePart> { if (it.quantity < 2) 0 else 1 }
                .thenBy { it.quantity }
                .thenBy { it.id }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredReports: StateFlow<List<TechnicianReport>> = combine(
        rawReports,
        _filterParams
    ) { reports, filter ->
        val q = filter.query.trim().lowercase()
        val filtered = reports.filter { r ->
            val matchStatus = filter.status == "ทั้งหมด" || r.status == filter.status
            val matchDate = filter.date.isBlank() || r.reportDate == filter.date
            val matchOp = filter.operator.isBlank() || r.operator.split(",").map { it.trim() }.contains(filter.operator)
            val matchMac = filter.machine.isBlank() || r.machineName == filter.machine
            val matchText = q.isBlank() || listOf(
                r.reportId,
                r.machineName,
                r.unit,
                r.problem,
                r.operator,
                r.spareParts,
                r.remarks,
                r.actionTaken
            ).joinToString(" ").lowercase().contains(q)

            matchStatus && matchDate && matchOp && matchMac && matchText
        }

        if (filter.sortDesc) filtered else filtered.reversed()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeReport: StateFlow<TechnicianReport?> = combine(
        rawReports,
        activeReportId
    ) { list, id ->
        list.find { it.reportId == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        viewModelScope.launch {
            repository.initDefaultDataIfNeeded()
            syncFromGoogleSheets(silentOnError = true)
        }
    }

    fun navigateTo(screen: AppScreen) {
        _currentScreen.value = screen
    }

    fun openDetail(id: String) {
        _activeReportId.value = id
        _currentScreen.value = AppScreen.DETAIL
    }

    fun openCreate() {
        _activeReportId.value = null
        _currentScreen.value = AppScreen.CREATE_EDIT
    }

    fun openEdit(id: String) {
        _activeReportId.value = id
        _currentScreen.value = AppScreen.CREATE_EDIT
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
        _filterParams.value = _filterParams.value.copy(query = q)
    }

    fun setSparePartSearchQuery(q: String) {
        _sparePartSearchQuery.value = q
    }

    fun setDateFilter(d: String) {
        _dateFilter.value = d
        _filterParams.value = _filterParams.value.copy(date = d)
    }

    fun setOperatorFilter(op: String) {
        _operatorFilter.value = op
        _filterParams.value = _filterParams.value.copy(operator = op)
    }

    fun setMachineFilter(m: String) {
        _machineFilter.value = m
        _filterParams.value = _filterParams.value.copy(machine = m)
    }

    fun setStatusFilter(s: String) {
        _statusFilter.value = s
        _filterParams.value = _filterParams.value.copy(status = s)
    }

    fun toggleSort() {
        val next = !_sortDesc.value
        _sortDesc.value = next
        _filterParams.value = _filterParams.value.copy(sortDesc = next)
    }

    fun clearAllFilters() {
        _searchQuery.value = ""
        _dateFilter.value = ""
        _operatorFilter.value = ""
        _machineFilter.value = ""
        _statusFilter.value = "ทั้งหมด"
        _filterParams.value = FilterParams()
        showSnackbar("ล้างตัวกรองการค้นหาทั้งหมดแล้ว")
    }

    fun saveReport(
        report: TechnicianReport,
        usedSpareParts: List<UsedSparePartEntry> = emptyList(),
        isNewReport: Boolean = true,
        shareToLineContext: Context? = null,
        onComplete: () -> Unit = {}
    ) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                var reportFile: File? = null
                var base64Jpg: String? = null
                val currentStock = rawSpareParts.value
                try {
                    val (file, b64) = ReportImageExporter.saveReportAsJpgWithBase64(
                        getApplication(),
                        report,
                        stockParts = currentStock
                    )
                    reportFile = file
                    base64Jpg = b64
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                val syncResult = repository.saveReport(
                    report = report,
                    usedSpareParts = usedSpareParts,
                    deductStock = isNewReport,
                    reportJpgFile = reportFile,
                    base64Jpg = base64Jpg
                )

                _activeReportId.value = report.reportId
                _currentScreen.value = AppScreen.DETAIL

                if (shareToLineContext != null) {
                    try {
                        val shareIntent = ReportImageExporter.shareReportJpg(
                            shareToLineContext,
                            report,
                            toLine = true,
                            stockParts = rawSpareParts.value
                        )
                        val pm = shareToLineContext.packageManager
                        val activities = pm.queryIntentActivities(shareIntent, 0)
                        if (activities.isNotEmpty()) {
                            shareToLineContext.startActivity(shareIntent)
                        } else {
                            val fallbackIntent = ReportImageExporter.shareReportJpg(
                                shareToLineContext,
                                report,
                                toLine = false,
                                stockParts = rawSpareParts.value
                            )
                            shareToLineContext.startActivity(Intent.createChooser(fallbackIntent, "แชร์ใบงานและรูปต้นฉบับเข้า LINE"))
                        }
                        showSnackbar("บันทึกใบงาน ${report.reportId} ซิงค์ข้อมูลลง Google Sheets & Drive และเตรียมส่งรูปเข้า LINE สำเร็จ!")
                    } catch (e: Exception) {
                        showSnackbar("บันทึกใบงาน ${report.reportId} สำเร็จ! (${e.message})")
                    }
                } else {
                    if (syncResult.isSuccess) {
                        showSnackbar("บันทึกใบงาน ${report.reportId} ซิงค์ลง Google Sheets & Drive และอัปเดตสต๊อกสำเร็จ!")
                    } else {
                        showSnackbar("บันทึกใบงาน ${report.reportId} และเซฟรูป .JPG ลงคลังภาพมือถือสำเร็จ!")
                    }
                }
            } finally {
                _isSyncing.value = false
                onComplete()
            }
        }
    }

    fun saveSparePart(part: SparePart, onSaved: (SparePart) -> Unit = {}) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val (saved, synced) = repository.saveSparePart(part)
                if (synced) {
                    showSnackbar("บันทึกอะไหล่ ${saved.name} (${saved.id}) ซิงค์รูปอะไหล่ & QR Code ลง Google Drive สำเร็จ!")
                } else {
                    showSnackbar("บันทึกรายการอะไหล่ ${saved.name} (${saved.id}) พร้อมสร้าง QR Code สำเร็จ!")
                }
                onSaved(saved)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun withdrawSpareParts(
        entries: List<UsedSparePartEntry>,
        operatorSummary: String = "",
        machineName: String = "",
        unitName: String = "",
        remarks: String = "",
        onError: (String) -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val result = repository.withdrawSpareParts(
                    entries = entries,
                    operator = operatorSummary,
                    machineName = machineName,
                    unitName = unitName,
                    remarks = remarks
                )
                result.fold(
                    onSuccess = {
                        val totalItems = entries.sumOf { it.quantityUsed }
                        val byWho = if (operatorSummary.isNotBlank()) " โดย $operatorSummary" else ""
                        showSnackbar("✅ เบิกอะไหล่สำเร็จ (${entries.size} รายการ รวม $totalItems ชิ้น)$byWho และบันทึกลงแผ่นงาน 'รายการเบิกอะไหล่' แล้ว!")
                        onComplete()
                    },
                    onFailure = { err ->
                        val msg = err.message?.takeIf { it.isNotBlank() } ?: "เบิกอะไหล่ไม่สำเร็จ"
                        showSnackbar("❌ เบิกอะไหล่ไม่สำเร็จ: $msg")
                        onError(msg)
                    }
                )
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun deleteSparePart(id: String) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val synced = repository.deleteSparePart(id)
                if (synced) {
                    showSnackbar("ลบรายการอะไหล่รหัส $id และอัปเดตฐานข้อมูล Google Sheets เรียบร้อยแล้ว")
                } else {
                    showSnackbar("ลบรายการอะไหล่รหัส $id เรียบร้อยแล้ว")
                }
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun deleteReport(id: String) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val synced = repository.deleteReport(id)
                if (_activeReportId.value == id) {
                    _activeReportId.value = null
                }
                _currentScreen.value = AppScreen.BROWSE
                if (synced) {
                    showSnackbar("ลบใบงาน $id และอัปเดตฐานข้อมูล Google Sheets เรียบร้อยแล้ว")
                } else {
                    showSnackbar("ลบใบงาน $id เรียบร้อยแล้ว")
                }
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun saveGasUrl(url: String) {
        val cleanUrl = repository.saveGasUrl(url)
        _gasUrl.value = cleanUrl
        showSnackbar("บันทึกลิงก์ Web App URL ($cleanUrl) เรียบร้อยแล้ว")
        syncFromGoogleSheets(silentOnError = false)
    }

    fun testGasConnection(
        rawUrl: String,
        onResult: (Result<com.example.data.remote.GasReadResult>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.testGasConnection(rawUrl)
            onResult(res)
        }
    }

    fun syncFromGoogleSheets(silentOnError: Boolean = false) {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val res = repository.syncFromGoogleSheets()
                res.onSuccess { count ->
                    showSnackbar("ซิงค์สำเร็จ! อัปเดตข้อมูล $count รายการจาก Google Sheets")
                }.onFailure { err ->
                    if (!silentOnError) {
                        showSnackbar("เกิดข้อผิดพลาดในการซิงค์: ${err.message ?: "ไม่สามารถเชื่อมต่อได้"}")
                    }
                }
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun showSnackbar(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    suspend fun exportCsv(): File {
        return repository.exportCsv(rawReports.value)
    }

    suspend fun saveReportAsJpg(context: Context, report: TechnicianReport): File {
        return ReportImageExporter.saveReportAsJpgFile(context, report, stockParts = rawSpareParts.value)
    }

    suspend fun shareReportJpg(context: Context, report: TechnicianReport, toLine: Boolean): Intent {
        return ReportImageExporter.shareReportJpg(context, report, toLine, stockParts = rawSpareParts.value)
    }

    fun generateNewReportId(): String {
        return repository.generateNewReportId(rawReports.value.size)
    }

    fun generateNextSparePartId(): String {
        val list = rawSpareParts.value
        val maxNum = list.mapNotNull { it.id.removePrefix("SP-").toIntOrNull() }.maxOrNull() ?: list.size
        return "SP-%03d".format(maxNum + 1)
    }
}
