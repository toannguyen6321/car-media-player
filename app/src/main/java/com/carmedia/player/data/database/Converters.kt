package com.carmedia.player.data.database

import androidx.room.TypeConverter
import com.carmedia.player.core.model.FileOperationState
import com.carmedia.player.core.model.FileOperationType
import com.carmedia.player.core.model.MediaType

/** Enums stored by name so reordering enum constants never corrupts data. */
class Converters {
    @TypeConverter fun mediaTypeToString(v: MediaType): String = v.name
    @TypeConverter fun stringToMediaType(v: String): MediaType = MediaType.valueOf(v)

    @TypeConverter fun opTypeToString(v: FileOperationType): String = v.name
    @TypeConverter fun stringToOpType(v: String): FileOperationType = FileOperationType.valueOf(v)

    @TypeConverter fun opStateToString(v: FileOperationState): String = v.name
    @TypeConverter fun stringToOpState(v: String): FileOperationState = FileOperationState.valueOf(v)
}
