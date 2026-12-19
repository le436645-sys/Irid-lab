package com.example.core

/**
 * 3-tier implementation status required across all 17 modules.
 */
enum class ModuleCapabilityStatus(val labelVi: String, val labelEn: String) {
    IMPLEMENTED("Thực tế", "Live"),
    SIMULATION("Mô phỏng", "Simulation"),
    HYBRID_AI("Thực tế + AI", "Live + AI"),
    PENDING_BACKEND("Chờ API / Backend", "Pending Backend")
}

/**
 * 6-level scientific reliability provenance tags.
 */
enum class ProvenanceType(val labelVi: String, val labelEn: String) {
    VERIFIED_DATABASE("Dữ liệu xác thực CSDL", "Verified Database"),
    PUBLISHED_LITERATURE("Tài liệu công bố", "Published Literature"),
    DETERMINISTIC_CALC("Tính toán xác định", "Deterministic Calc"),
    SIMULATION("Mô phỏng lý thuyết", "Theoretical Simulation"),
    AI_ASSISTED("Dự đoán / Gợi ý AI", "AI-Assisted"),
    USER_OBSERVATION("Quan sát thực nghiệm", "User Observation")
}

/**
 * Language preference (default Vietnamese).
 */
enum class AppLang(val code: String) {
    VI("vi"),
    EN("en")
}

fun tr(lang: AppLang, vi: String, en: String): String = if (lang == AppLang.VI) vi else en

fun ModuleCapabilityStatus.label(lang: AppLang): String =
    if (lang == AppLang.VI) labelVi else labelEn

fun ProvenanceType.label(lang: AppLang): String =
    if (lang == AppLang.VI) labelVi else labelEn

/**
 * All 17 tiered modules in the Advanced Chemistry AI Workstation.
 */
enum class WorkstationModule(
    val number: Int,
    val group: ModuleGroup,
    val titleVi: String,
    val titleEn: String,
    val status: ModuleCapabilityStatus,
    val testTag: String
) {
    DASHBOARD(1, ModuleGroup.RESEARCH_AI, "Tổng quan", "Dashboard", ModuleCapabilityStatus.IMPLEMENTED, "mod_dashboard"),
    AI_ASSISTANT(2, ModuleGroup.RESEARCH_AI, "Trợ lý AI Hóa học", "AI Assistant", ModuleCapabilityStatus.IMPLEMENTED, "mod_ai_assistant"),
    SYNTHESIS_RESEARCH(4, ModuleGroup.RESEARCH_AI, "Nghiên cứu Tổng hợp", "Synthesis Research", ModuleCapabilityStatus.HYBRID_AI, "mod_synthesis"),
    PROJECTS(15, ModuleGroup.RESEARCH_AI, "Dự án Nghiên cứu", "Research Projects", ModuleCapabilityStatus.IMPLEMENTED, "mod_projects"),

    EXPERIMENTAL_LAB(3, ModuleGroup.LAB_SIMULATION, "Trợ lý Thí nghiệm", "Experimental Lab", ModuleCapabilityStatus.HYBRID_AI, "mod_exp_lab"),
    VIRTUAL_EXPERIMENTS(14, ModuleGroup.LAB_SIMULATION, "Thí nghiệm Ảo", "Virtual Experiments", ModuleCapabilityStatus.SIMULATION, "mod_virtual_exp"),
    NOTEBOOK(12, ModuleGroup.LAB_SIMULATION, "Sổ tay Lab (ELN)", "Lab Notebook", ModuleCapabilityStatus.IMPLEMENTED, "mod_notebook"),

    CHEMICAL_DB(5, ModuleGroup.DATA_COMPUTE, "CSDL Hóa chất", "Chemical Database", ModuleCapabilityStatus.IMPLEMENTED, "mod_chem_db"),
    MOLECULAR_LAB(6, ModuleGroup.DATA_COMPUTE, "Phòng Phân tử", "Molecular Lab", ModuleCapabilityStatus.PENDING_BACKEND, "mod_molecular"),
    REACTION_ANALYSIS(7, ModuleGroup.DATA_COMPUTE, "Phân tích Phản ứng", "Reaction Analysis", ModuleCapabilityStatus.IMPLEMENTED, "mod_reaction"),
    SPECTROSCOPY(8, ModuleGroup.DATA_COMPUTE, "Phân tích Phổ", "Spectroscopy", ModuleCapabilityStatus.HYBRID_AI, "mod_spectroscopy"),
    EXPERIMENTAL_DATA(9, ModuleGroup.DATA_COMPUTE, "Xử lý Dữ liệu", "Data Analysis", ModuleCapabilityStatus.IMPLEMENTED, "mod_exp_data"),

    INVENTORY(10, ModuleGroup.LAB_MANAGEMENT, "Kho Hóa chất", "Chemical Inventory", ModuleCapabilityStatus.IMPLEMENTED, "mod_inventory"),
    EQUIPMENT(11, ModuleGroup.LAB_MANAGEMENT, "Thiết bị Lab", "Lab Equipment", ModuleCapabilityStatus.IMPLEMENTED, "mod_equipment"),
    LIBRARY(13, ModuleGroup.LAB_MANAGEMENT, "Thư viện Khoa học", "Scientific Library", ModuleCapabilityStatus.IMPLEMENTED, "mod_library"),

    AI_SETTINGS(16, ModuleGroup.SYSTEM, "Quản lý Model AI", "AI Model Settings", ModuleCapabilityStatus.PENDING_BACKEND, "mod_ai_settings"),
    APP_SETTINGS(17, ModuleGroup.SYSTEM, "Cài đặt Ứng dụng", "App Settings", ModuleCapabilityStatus.IMPLEMENTED, "mod_app_settings")
}

enum class ModuleGroup(val titleVi: String, val titleEn: String) {
    RESEARCH_AI("Nghiên cứu & AI", "Research & AI"),
    LAB_SIMULATION("Thí nghiệm & Mô phỏng", "Experiments & Simulation"),
    DATA_COMPUTE("Dữ liệu & Tính toán", "Data & Computing"),
    LAB_MANAGEMENT("Quản trị Phòng Lab", "Lab Management"),
    SYSTEM("Hệ thống & AI", "System & AI")
}

fun WorkstationModule.title(lang: AppLang): String = if (lang == AppLang.VI) titleVi else titleEn
fun ModuleGroup.title(lang: AppLang): String = if (lang == AppLang.VI) titleVi else titleEn
