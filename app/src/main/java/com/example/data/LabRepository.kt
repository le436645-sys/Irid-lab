package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class LabRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Vui lòng đăng nhập bằng Google trước khi truy cập dữ liệu đám mây.")

    private fun <T> observeCollection(
        collectionName: String,
        clazz: Class<T>,
        orderByField: String = "updatedAt"
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$collectionName"
        emitAll(
            db.collection("users").document(uid).collection(collectionName)
                .orderBy(orderByField, Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw fsError ?: error
                }
        )
    }

    fun observeChemicals(): Flow<List<ChemicalItem>> =
        observeCollection("chemicals", ChemicalItem::class.java)

    fun observeEquipment(): Flow<List<LabEquipment>> =
        observeCollection("equipment", LabEquipment::class.java)

    fun observeNotebooks(): Flow<List<NotebookEntry>> =
        observeCollection("notebooks", NotebookEntry::class.java)

    fun observeProjects(): Flow<List<ResearchProject>> =
        observeCollection("projects", ResearchProject::class.java)

    fun observeLibrary(): Flow<List<LibraryReference>> =
        observeCollection("library", LibraryReference::class.java)

    fun observeAiThreads(): Flow<List<AiThread>> =
        observeCollection("ai_threads", AiThread::class.java)

    fun observeCalculations(): Flow<List<CalculationRecord>> =
        observeCollection("calculations", CalculationRecord::class.java, orderByField = "createdAt")

    suspend fun addChemical(item: ChemicalItem): Result<String> = runWrite("chemicals", OperationType.CREATE) { uid ->
        require(item.name.trim().isNotEmpty()) { "Tên hóa chất không được để trống." }
        require(item.formula.trim().isNotEmpty()) { "Công thức hóa học không được để trống." }
        require(item.quantity >= 0.0) { "Số lượng phải ≥ 0." }
        val ref = db.collection("users").document(uid).collection("chemicals").document()
        val payload = mapOf(
            "userId" to uid,
            "name" to item.name.trim().take(160),
            "formula" to item.formula.trim().take(80),
            "casNumber" to item.casNumber.trim().take(40).ifBlank { null },
            "molecularWeight" to item.molecularWeight.takeIf { it > 0.0 },
            "concentration" to item.concentration.trim().take(60).ifBlank { null },
            "quantity" to item.quantity.coerceIn(0.0, 1_000_000.0),
            "unit" to item.unit.trim().take(24).ifBlank { "g" },
            "location" to item.location.trim().take(120).ifBlank { null },
            "expirationDate" to item.expirationDate.trim().take(32).ifBlank { null },
            "openedDate" to item.openedDate.trim().take(32).ifBlank { null },
            "ghsCategory" to item.ghsCategory.trim().take(80).ifBlank { "Chưa phân loại" },
            "incompatibilityGroup" to item.incompatibilityGroup.trim().take(60).ifBlank { "NEUTRAL" },
            "sdsNote" to item.sdsNote.trim().take(1000).ifBlank { null },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
        ref.id
    }

    suspend fun deleteDocument(collection: String, docId: String): Result<Unit> =
        runWrite("$collection/$docId", OperationType.DELETE) { uid ->
            require(docId.isNotBlank()) { "Mã tài liệu không hợp lệ." }
            db.collection("users").document(uid).collection(collection).document(docId).delete().await()
        }

    suspend fun addEquipment(item: LabEquipment): Result<String> = runWrite("equipment", OperationType.CREATE) { uid ->
        require(item.name.trim().isNotEmpty()) { "Tên thiết bị không được để trống." }
        val status = EquipmentStatus.fromRaw(item.status).name
        val ref = db.collection("users").document(uid).collection("equipment").document()
        val payload = mapOf(
            "userId" to uid,
            "name" to item.name.trim().take(160),
            "category" to item.category.trim().take(80).ifBlank { "Thiết bị đo" },
            "status" to status,
            "principle" to item.principle.trim().take(1500).ifBlank { null },
            "purpose" to item.purpose.trim().take(1000).ifBlank { null },
            "maintenanceNote" to item.maintenanceNote.trim().take(1500).ifBlank { null },
            "nextCalibrationDate" to item.nextCalibrationDate.trim().take(32).ifBlank { null },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
        ref.id
    }

    suspend fun updateEquipmentStatus(docId: String, status: EquipmentStatus): Result<Unit> =
        runWrite("equipment/$docId", OperationType.UPDATE) { uid ->
            db.collection("users").document(uid).collection("equipment").document(docId)
                .update(mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
        }

    suspend fun addNotebook(entry: NotebookEntry): Result<String> = runWrite("notebooks", OperationType.CREATE) { uid ->
        require(entry.title.trim().isNotEmpty()) { "Tiêu đề thí nghiệm không được để trống." }
        require(entry.objective.trim().isNotEmpty()) { "Mục tiêu thí nghiệm không được để trống." }
        val ref = db.collection("users").document(uid).collection("notebooks").document()
        val code = entry.experimentCode.trim().ifBlank { "ELN-${(System.currentTimeMillis() % 100000)}" }.take(40)
        val payload = mapOf(
            "userId" to uid,
            "experimentCode" to code,
            "title" to entry.title.trim().take(200),
            "projectId" to entry.projectId.trim().take(128).ifBlank { null },
            "objective" to entry.objective.trim().take(2000),
            "background" to entry.background.trim().take(3000).ifBlank { null },
            "materials" to entry.materials.trim().take(2500).ifBlank { null },
            "observations" to entry.observations.trim().take(5000),
            "results" to entry.results.trim().take(4000).ifBlank { null },
            "analysis" to entry.analysis.trim().take(4000).ifBlank { null },
            "errorNotes" to entry.errorNotes.trim().take(2000).ifBlank { null },
            "conclusion" to entry.conclusion.trim().take(2500).ifBlank { null },
            "safetyNotes" to entry.safetyNotes.trim().take(2500).ifBlank { null },
            "provenanceLabel" to entry.provenanceLabel.trim().take(80).ifBlank { "USER_OBSERVATION" },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
        ref.id
    }

    suspend fun addProject(project: ResearchProject): Result<String> = runWrite("projects", OperationType.CREATE) { uid ->
        require(project.title.trim().isNotEmpty()) { "Tên dự án không được để trống." }
        require(project.researchQuestion.trim().isNotEmpty()) { "Câu hỏi nghiên cứu không được để trống." }
        val ref = db.collection("users").document(uid).collection("projects").document()
        val payload = mapOf(
            "userId" to uid,
            "title" to project.title.trim().take(200),
            "researchQuestion" to project.researchQuestion.trim().take(2000),
            "stage" to project.stage.trim().take(80).ifBlank { ResearchStage.RESEARCH_QUESTION.name },
            "progressPercent" to project.progressPercent.coerceIn(0, 100),
            "notes" to project.notes.trim().take(3000).ifBlank { null },
            "linkedNotebookCount" to project.linkedNotebookCount.coerceAtLeast(0),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
        ref.id
    }

    suspend fun advanceProjectStage(docId: String, stage: ResearchStage): Result<Unit> =
        runWrite("projects/$docId", OperationType.UPDATE) { uid ->
            db.collection("users").document(uid).collection("projects").document(docId)
                .update(
                    mapOf(
                        "stage" to stage.name,
                        "progressPercent" to stage.defaultProgress,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }

    suspend fun addLibraryDoc(doc: LibraryReference): Result<String> = runWrite("library", OperationType.CREATE) { uid ->
        require(doc.title.trim().isNotEmpty()) { "Tiêu đề tài liệu không được để trống." }
        val ref = db.collection("users").document(uid).collection("library").document()
        val payload = mapOf(
            "userId" to uid,
            "title" to doc.title.trim().take(250),
            "folder" to doc.folder.trim().take(80).ifBlank { "Chung" },
            "authors" to doc.authors.trim().take(300).ifBlank { null },
            "year" to doc.year.takeIf { it in 1800..2100 },
            "doi" to doc.doi.trim().take(120).ifBlank { null },
            "url" to doc.url.trim().take(500).ifBlank { null },
            "notes" to doc.notes.trim().take(4000).ifBlank { null },
            "aiSummary" to doc.aiSummary.trim().take(4000).ifBlank { null },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
        ref.id
    }

    suspend fun saveAiThread(
        existingId: String?,
        title: String,
        mode: String,
        lastModel: String,
        messages: List<String>
    ): Result<String> = runWrite("ai_threads", if (existingId == null) OperationType.CREATE else OperationType.UPDATE) { uid ->
        val safeMsgs = messages.takeLast(60).map { it.take(3500) }
        val col = db.collection("users").document(uid).collection("ai_threads")
        if (existingId.isNullOrBlank()) {
            val ref = col.document()
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().ifBlank { "Hội thoại hóa học" }.take(200),
                    "mode" to mode.take(60).ifBlank { "GENERAL" },
                    "lastModel" to lastModel.take(80).ifBlank { "gemini-4-hydrogen" },
                    "messages" to safeMsgs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            ref.id
        } else {
            col.document(existingId).update(
                mapOf(
                    "title" to title.trim().ifBlank { "Hội thoại hóa học" }.take(200),
                    "mode" to mode.take(60).ifBlank { "GENERAL" },
                    "lastModel" to lastModel.take(80).ifBlank { "gemini-4-hydrogen" },
                    "messages" to safeMsgs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            existingId
        }
    }

    suspend fun saveCalculation(record: CalculationRecord): Result<String> = runWrite("calculations", OperationType.CREATE) { uid ->
        val ref = db.collection("users").document(uid).collection("calculations").document()
        val payload = mapOf(
            "userId" to uid,
            "category" to record.category.trim().take(60).ifBlank { "GENERAL" },
            "title" to record.title.trim().take(200).ifBlank { "Tính toán" },
            "inputSummary" to record.inputSummary.take(1500),
            "resultSummary" to record.resultSummary.take(2000),
            "formulaUsed" to record.formulaUsed.take(1000),
            "assumptions" to record.assumptions.take(1500).ifBlank { null },
            "provenanceType" to record.provenanceType.take(80).ifBlank { "DETERMINISTIC_CALC" },
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
        ref.id
    }

    private suspend fun <T> runWrite(
        relativePath: String,
        op: OperationType,
        block: suspend (uid: String) -> T
    ): Result<T> {
        var fullPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/$relativePath"
        return try {
            val uid = requireUserId()
            fullPath = "users/$uid/$relativePath"
            Result.success(block(uid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, fullPath)
            Result.failure(e)
        }
    }
}
