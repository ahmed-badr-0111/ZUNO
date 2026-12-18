package com.ahmedbadr.myai.data.local

import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.RoomDatabase
import com.ahmedbadr.myai.data.local.entity.ApiAccountEntity
import com.ahmedbadr.myai.data.local.entity.ConversationEntity
import com.ahmedbadr.myai.data.local.entity.MessageEntity
import com.ahmedbadr.myai.data.local.entity.ModelSettingsEntity

/**
 * Temporary schema-export fixtures. These classes are removed after their
 * generated v1/v2 snapshots are copied to MyAiDatabase's schema history.
 */
@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["conversationId", "createdAt"])]
)
data class MessageEntityV1Snapshot(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String,
    val content: String,
    val createdAt: Long,
    val modelId: String? = null,
    val status: String = "complete",
    val attachmentsJson: String? = null
)

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntityV1Snapshot::class,
        ModelSettingsEntity::class,
        ApiAccountEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class SchemaV1ExportDatabase : RoomDatabase()

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        ModelSettingsEntity::class,
        ApiAccountEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class SchemaV2ExportDatabase : RoomDatabase()
