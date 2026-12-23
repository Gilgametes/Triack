package com.triack.app.data.sync

import com.triack.app.core.di.IoDispatcher
import com.triack.app.data.di.BaseOkHttpClient
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

@Singleton
class GoogleDriveAppDataSyncClient internal constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val ioDispatcher: CoroutineDispatcher,
    private val driveV3BaseUrl: String,
    private val driveUploadV3BaseUrl: String,
) {
    @Inject
    constructor(
        @BaseOkHttpClient okHttpClient: OkHttpClient,
        json: Json,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ) : this(
        okHttpClient = okHttpClient,
        json = json,
        ioDispatcher = ioDispatcher,
        driveV3BaseUrl = DEFAULT_DRIVE_V3_BASE,
        driveUploadV3BaseUrl = DEFAULT_DRIVE_UPLOAD_V3_BASE,
    )
    suspend fun findSyncFileId(accessToken: String): String? = withContext(ioDispatcher) {
        val url = "${driveV3BaseUrl.trimEnd('/')}/files"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("spaces", "appDataFolder")
            .addQueryParameter("q", "name = '$SYNC_FILE_NAME' and trashed = false")
            .addQueryParameter("fields", "files(id,name,modifiedTime)")
            .addQueryParameter("pageSize", "1")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Google Drive lookup failed (HTTP ${response.code})")
            }
            val parsed = json.decodeFromString(DriveFileListResponse.serializer(), body)
            parsed.files.firstOrNull()?.id
        }
    }

    suspend fun downloadSyncFile(accessToken: String, fileId: String): String? =
        withContext(ioDispatcher) {
            val url = "${driveV3BaseUrl.trimEnd('/')}/files/$fileId"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("alt", "media")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (response.code == 404) return@withContext null
                if (!response.isSuccessful) {
                    throw IllegalStateException("Google Drive download failed (HTTP ${response.code})")
                }
                response.body?.string()
            }
        }

    suspend fun uploadSyncFile(
        accessToken: String,
        existingFileId: String?,
        jsonContent: String,
    ): String = withContext(ioDispatcher) {
        if (existingFileId != null) {
            val patchUrl = "${driveUploadV3BaseUrl.trimEnd('/')}/files/$existingFileId"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("uploadType", "media")
                .build()
            val request = Request.Builder()
                .url(patchUrl)
                .header("Authorization", "Bearer $accessToken")
                .patch(jsonContent.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Google Drive update failed (HTTP ${response.code})")
                }
                runCatching {
                    json.decodeFromString(DriveFileMetaDto.serializer(), body).id
                }.getOrNull() ?: existingFileId
            }
        } else {
            val metadataJson = json.encodeToString(
                DriveFileCreateMetadata.serializer(),
                DriveFileCreateMetadata(
                    name = SYNC_FILE_NAME,
                    parents = listOf("appDataFolder"),
                    mimeType = "application/json",
                ),
            )
            val multipartBody = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(metadataJson.toRequestBody(JSON_MEDIA_TYPE))
                .addPart(jsonContent.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            val postUrl = "${driveUploadV3BaseUrl.trimEnd('/')}/files"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("uploadType", "multipart")
                .build()

            val request = Request.Builder()
                .url(postUrl)
                .header("Authorization", "Bearer $accessToken")
                .post(multipartBody)
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Google Drive create failed (HTTP ${response.code})")
                }
                json.decodeFromString(DriveFileMetaDto.serializer(), body).id
            }
        }
    }

    @Serializable
    private data class DriveFileListResponse(
        @SerialName("files") val files: List<DriveFileMetaDto> = emptyList(),
    )

    @Serializable
    private data class DriveFileMetaDto(
        @SerialName("id") val id: String,
        @SerialName("name") val name: String? = null,
    )

    @Serializable
    private data class DriveFileCreateMetadata(
        @SerialName("name") val name: String,
        @SerialName("parents") val parents: List<String>,
        @SerialName("mimeType") val mimeType: String,
    )

    companion object {
        const val SYNC_FILE_NAME = "media-tracker-sync.json"
        private const val DEFAULT_DRIVE_V3_BASE = "https://www.googleapis.com/drive/v3"
        private const val DEFAULT_DRIVE_UPLOAD_V3_BASE = "https://www.googleapis.com/upload/drive/v3"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
