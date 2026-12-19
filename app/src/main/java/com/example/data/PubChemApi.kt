package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import java.io.IOException
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val PUBCHEM_BASE = "https://pubchem.ncbi.nlm.nih.gov/rest/pug/"
private const val PROPS = "MolecularFormula,MolecularWeight,IUPACName,CanonicalSMILES,InChI,InChIKey,XLogP,TPSA,HBondDonorCount,HBondAcceptorCount,Charge"

@JsonClass(generateAdapter = true)
data class PubChemResponse(
    @Json(name = "PropertyTable") val propertyTable: PropertyTable? = null
)

@JsonClass(generateAdapter = true)
data class PropertyTable(
    @Json(name = "Properties") val properties: List<PubChemPropertyDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PubChemPropertyDto(
    @Json(name = "CID") val cid: Long? = null,
    @Json(name = "MolecularFormula") val molecularFormula: String? = null,
    @Json(name = "MolecularWeight") val molecularWeight: String? = null,
    @Json(name = "IUPACName") val iupacName: String? = null,
    @Json(name = "CanonicalSMILES") val canonicalSmiles: String? = null,
    @Json(name = "ConnectivitySMILES") val connectivitySmiles: String? = null,
    @Json(name = "InChI") val inchi: String? = null,
    @Json(name = "InChIKey") val inchiKey: String? = null,
    @Json(name = "XLogP") val xLogP: Double? = null,
    @Json(name = "TPSA") val tpsa: Double? = null,
    @Json(name = "HBondDonorCount") val hBondDonorCount: Int? = null,
    @Json(name = "HBondAcceptorCount") val hBondAcceptorCount: Int? = null,
    @Json(name = "Charge") val charge: Int? = null
)

interface PubChemService {
    @GET("compound/name/{name}/property/$PROPS/JSON")
    suspend fun getByName(@Path(value = "name", encoded = true) encodedName: String): PubChemResponse

    @GET("compound/cid/{cid}/property/$PROPS/JSON")
    suspend fun getByCid(@Path("cid") cid: String): PubChemResponse

    @GET("compound/fastformula/{formula}/property/$PROPS/JSON")
    suspend fun getByFormula(@Path(value = "formula", encoded = true) formula: String): PubChemResponse
}

data class VerifiedCompound(
    val query: String,
    val cid: Long,
    val molecularFormula: String,
    val molecularWeight: Double,
    val iupacName: String,
    val smiles: String,
    val inchi: String,
    val inchiKey: String,
    val xLogP: Double?,
    val tpsa: Double?,
    val hBondDonors: Int?,
    val hBondAcceptors: Int?,
    val formalCharge: Int?,
    val imageUrl2D: String,
    val sourceUrl: String,
    val retrievedAt: String,
    val fromCache: Boolean
)

class PubChemRepository {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val api: PubChemService = Retrofit.Builder()
        .baseUrl(PUBCHEM_BASE)
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(PubChemService::class.java)

    private val cache = LinkedHashMap<String, List<VerifiedCompound>>()

    suspend fun search(rawQuery: String, searchType: PubChemSearchType): Result<List<VerifiedCompound>> =
        withContext(Dispatchers.IO) {
            val q = rawQuery.trim()
            if (q.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Vui lòng nhập tên hóa chất, công thức hoặc CID."))
            }
            val cacheKey = "${searchType.name}:${q.lowercase(Locale.ROOT)}"
            try {
                val encoded = URLEncoder.encode(q, "UTF-8").replace("+", "%20")
                val response = when (searchType) {
                    PubChemSearchType.NAME -> api.getByName(encoded)
                    PubChemSearchType.CID -> api.getByCid(q.filter { it.isDigit() }.ifEmpty { "0" })
                    PubChemSearchType.FORMULA -> api.getByFormula(encoded)
                }
                val nowStr = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.ROOT).format(Date())
                val items = response.propertyTable?.properties.orEmpty().take(12).mapNotNull { dto ->
                    val cid = dto.cid ?: return@mapNotNull null
                    VerifiedCompound(
                        query = q,
                        cid = cid,
                        molecularFormula = dto.molecularFormula.orEmpty(),
                        molecularWeight = dto.molecularWeight?.toDoubleOrNull() ?: 0.0,
                        iupacName = dto.iupacName ?: "Không có dữ liệu IUPAC",
                        smiles = dto.canonicalSmiles ?: dto.connectivitySmiles.orEmpty(),
                        inchi = dto.inchi.orEmpty(),
                        inchiKey = dto.inchiKey.orEmpty(),
                        xLogP = dto.xLogP,
                        tpsa = dto.tpsa,
                        hBondDonors = dto.hBondDonorCount,
                        hBondAcceptors = dto.hBondAcceptorCount,
                        formalCharge = dto.charge,
                        imageUrl2D = "https://pubchem.ncbi.nlm.nih.gov/rest/pug/compound/cid/$cid/PNG?image_size=large",
                        sourceUrl = "https://pubchem.ncbi.nlm.nih.gov/compound/$cid",
                        retrievedAt = nowStr,
                        fromCache = false
                    )
                }
                if (items.isEmpty()) {
                    Result.failure(NoSuchElementException("Không tìm thấy hợp chất khớp trên PubChem cho '$q'."))
                } else {
                    synchronized(cache) {
                        if (cache.size >= 40) cache.remove(cache.keys.first())
                        cache[cacheKey] = items
                    }
                    Result.success(items)
                }
            } catch (e: HttpException) {
                if (e.code() == 404) {
                    Result.failure(NoSuchElementException("PubChem không tìm thấy chất '$q' (HTTP 404)."))
                } else if (e.code() == 429 || e.code() == 503) {
                    val cached = synchronized(cache) { cache[cacheKey] }
                    if (cached != null) {
                        Result.success(cached.map { it.copy(fromCache = true) })
                    } else {
                        Result.failure(IOException("PubChem đang giới hạn tốc độ hoặc quá tải (HTTP ${e.code()}). Vui lòng thử lại sau vài giây."))
                    }
                } else {
                    Result.failure(IOException("Lỗi máy chủ PubChem (HTTP ${e.code()})."))
                }
            } catch (e: IOException) {
                val cached = synchronized(cache) { cache[cacheKey] }
                if (cached != null) {
                    Result.success(cached.map { it.copy(fromCache = true) })
                } else {
                    Result.failure(IOException("Không có kết nối Internet hoặc hết thời gian chờ tới PubChem."))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}

enum class PubChemSearchType(val labelVi: String, val labelEn: String) {
    NAME("Tên chất", "Name"),
    FORMULA("Công thức", "Formula"),
    CID("PubChem CID", "CID")
}
