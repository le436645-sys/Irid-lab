package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ChemicalItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val formula: String = "",
    val casNumber: String = "",
    val molecularWeight: Double = 0.0,
    val concentration: String = "",
    val quantity: Double = 0.0,
    val unit: String = "g",
    val location: String = "",
    val expirationDate: String = "",
    val openedDate: String = "",
    val ghsCategory: String = "Chưa phân loại",
    val incompatibilityGroup: String = "NEUTRAL",
    val sdsNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LabEquipment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "Thiết bị đo",
    val status: String = "ACTIVE",
    val principle: String = "",
    val purpose: String = "",
    val maintenanceNote: String = "",
    val nextCalibrationDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class EquipmentStatus(val labelVi: String, val labelEn: String) {
    ACTIVE("Đang hoạt động", "Active"),
    MAINTENANCE("Đang bảo trì", "Maintenance"),
    CALIBRATION_DUE("Đến hạn hiệu chuẩn", "Calibration Due"),
    OUT_OF_SERVICE("Ngưng sử dụng", "Out of Service");

    companion object {
        fun fromRaw(raw: String): EquipmentStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

@Keep
@IgnoreExtraProperties
data class NotebookEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val experimentCode: String = "",
    val title: String = "",
    val projectId: String = "",
    val objective: String = "",
    val background: String = "",
    val materials: String = "",
    val observations: String = "",
    val results: String = "",
    val analysis: String = "",
    val errorNotes: String = "",
    val conclusion: String = "",
    val safetyNotes: String = "",
    val provenanceLabel: String = "USER_OBSERVATION",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ResearchProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val researchQuestion: String = "",
    val stage: String = "RESEARCH_QUESTION",
    val progressPercent: Int = 10,
    val notes: String = "",
    val linkedNotebookCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class ResearchStage(val labelVi: String, val labelEn: String, val defaultProgress: Int) {
    RESEARCH_QUESTION("Câu hỏi nghiên cứu", "Research Question", 12),
    LITERATURE_REVIEW("Tổng quan tài liệu", "Literature Review", 25),
    EXPERIMENT_DESIGN("Thiết kế thí nghiệm", "Experiment Design", 38),
    SAFETY_ASSESSMENT("Đánh giá an toàn", "Safety Assessment", 50),
    EXPERIMENT_RECORD("Ghi nhận thực nghiệm", "Experiment Record", 65),
    DATA_ANALYSIS("Xử lý dữ liệu", "Data Analysis", 78),
    CHARACTERIZATION("Đặc trưng sản phẩm", "Characterization", 90),
    SCIENTIFIC_REPORT("Báo cáo khoa học", "Scientific Report", 100);

    companion object {
        fun fromRaw(raw: String): ResearchStage =
            entries.firstOrNull { it.name == raw } ?: RESEARCH_QUESTION
    }
}

@Keep
@IgnoreExtraProperties
data class LibraryReference(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val folder: String = "Chung",
    val authors: String = "",
    val year: Int = 2024,
    val doi: String = "",
    val url: String = "",
    val notes: String = "",
    val aiSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiThread(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val mode: String = "GENERAL",
    val lastModel: String = "gemini-3.5-flash-lite",
    val messages: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CalculationRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "",
    val title: String = "",
    val inputSummary: String = "",
    val resultSummary: String = "",
    val formulaUsed: String = "",
    val assumptions: String = "",
    val provenanceType: String = "DETERMINISTIC_CALC",
    @ServerTimestamp val createdAt: Timestamp? = null
)
