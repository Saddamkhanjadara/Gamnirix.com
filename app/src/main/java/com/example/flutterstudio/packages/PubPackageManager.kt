package com.example.flutterstudio.packages

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.File
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class PubSearchResponse(
    @Json(name = "packages") val packages: List<PubSearchPackageRef> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PubSearchPackageRef(
    @Json(name = "package") val packageName: String = ""
)

@JsonClass(generateAdapter = true)
data class PubPackageDetails(
    @Json(name = "name") val name: String = "",
    @Json(name = "latest") val latest: PubVersionInfo? = null
)

@JsonClass(generateAdapter = true)
data class PubVersionInfo(
    @Json(name = "version") val version: String = "",
    @Json(name = "pubspec") val pubspec: PubPackagePubspec? = null,
    @Json(name = "archive_url") val archiveUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class PubPackagePubspec(
    @Json(name = "description") val description: String? = null,
    @Json(name = "homepage") val homepage: String? = null
)

interface PubDevService {
    @GET("api/search")
    suspend fun searchPackages(@Query("q") query: String): PubSearchResponse

    @GET("api/packages/{name}")
    suspend fun getPackageDetails(@Path("name") name: String): PubPackageDetails
}

data class PubDependencyEntry(
    val name: String,
    val versionConstraint: String,
    val isDev: Boolean
)

data class PubSearchResultItem(
    val name: String,
    val latestVersion: String,
    val description: String,
    val archiveUrl: String?
)

class PubPackageManager {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val api: PubDevService = Retrofit.Builder()
        .baseUrl("https://pub.dev/")
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(PubDevService::class.java)

    suspend fun searchPubDev(query: String): Result<List<PubSearchResultItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@runCatching emptyList()
            val response = api.searchPackages(trimmed)
            val topRefs = response.packages.take(12)
            topRefs.mapNotNull { ref ->
                runCatching {
                    val details = api.getPackageDetails(ref.packageName)
                    PubSearchResultItem(
                        name = details.name,
                        latestVersion = details.latest?.version ?: "any",
                        description = details.latest?.pubspec?.description.orEmpty(),
                        archiveUrl = details.latest?.archiveUrl
                    )
                }.getOrNull()
            }
        }
    }

    suspend fun readDependencies(pubspecFile: File): List<PubDependencyEntry> = withContext(Dispatchers.IO) {
        if (!pubspecFile.exists()) return@withContext emptyList()
        val lines = pubspecFile.readLines()
        val result = mutableListOf<PubDependencyEntry>()
        var currentSection: String? = null

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            if (!line.startsWith(" ") && trimmed.endsWith(":")) {
                currentSection = trimmed.removeSuffix(":")
                continue
            }
            if ((currentSection == "dependencies" || currentSection == "dev_dependencies") &&
                line.startsWith("  ") && !line.startsWith("    ") && trimmed.contains(":")
            ) {
                val parts = trimmed.split(":", limit = 2)
                val pkgName = parts[0].trim()
                val version = parts.getOrNull(1)?.trim()?.ifBlank { "sdk" } ?: "any"
                if (pkgName != "flutter" && pkgName != "flutter_test") {
                    result.add(
                        PubDependencyEntry(
                            name = pkgName,
                            versionConstraint = version,
                            isDev = currentSection == "dev_dependencies"
                        )
                    )
                }
            }
        }
        result
    }

    suspend fun addOrUpdateDependency(
        pubspecFile: File,
        packageName: String,
        version: String,
        isDev: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(pubspecFile.exists()) { "pubspec.yaml not found" }
            val sectionHeader = if (isDev) "dev_dependencies:" else "dependencies:"
            val constraint = if (version.startsWith("^") || version.startsWith(">") || version == "any") {
                version
            } else {
                "^$version"
            }

            val lines = pubspecFile.readLines().toMutableList()
            val sectionIndex = lines.indexOfFirst { it.trim() == sectionHeader }

            if (sectionIndex == -1) {
                lines.add("")
                lines.add(sectionHeader)
                lines.add("  $packageName: $constraint")
            } else {
                var insertAt = sectionIndex + 1
                var replaced = false
                var idx = sectionIndex + 1
                while (idx < lines.size) {
                    val line = lines[idx]
                    val trimmed = line.trim()
                    if (trimmed.isNotEmpty() && !line.startsWith(" ") && !trimmed.startsWith("#")) {
                        break
                    }
                    if (line.startsWith("  ") && !line.startsWith("    ") && trimmed.startsWith("$packageName:")) {
                        lines[idx] = "  $packageName: $constraint"
                        replaced = true
                        break
                    }
                    if (trimmed.isNotEmpty()) {
                        insertAt = idx + 1
                    }
                    idx++
                }
                if (!replaced) {
                    lines.add(insertAt, "  $packageName: $constraint")
                }
            }

            val updatedText = lines.joinToString("\n") + "\n"
            pubspecFile.writeText(updatedText, Charsets.UTF_8)
            updatedText
        }
    }

    suspend fun removeDependency(pubspecFile: File, packageName: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(pubspecFile.exists()) { "pubspec.yaml not found" }
            val lines = pubspecFile.readLines().filterNot { line ->
                line.startsWith("  ") && !line.startsWith("    ") && line.trim().startsWith("$packageName:")
            }
            val updated = lines.joinToString("\n") + "\n"
            pubspecFile.writeText(updated, Charsets.UTF_8)
            updated
        }
    }
}
