package com.shidda.app.data.db

import androidx.room.TypeConverter

/** Enums are stored as their names, so a future rename is a migration, never silent data loss. */
class Converters {
    @TypeConverter fun exerciseStatusToString(v: ExerciseStatus?): String? = v?.name
    @TypeConverter fun stringToExerciseStatus(v: String?): ExerciseStatus? =
        v?.let { ExerciseStatus.valueOf(it) }

    @TypeConverter fun sessionSourceToString(v: SessionSource?): String? = v?.name
    @TypeConverter fun stringToSessionSource(v: String?): SessionSource? =
        v?.let { SessionSource.valueOf(it) }

    @TypeConverter fun recordTypeToString(v: RecordType?): String? = v?.name
    @TypeConverter fun stringToRecordType(v: String?): RecordType? =
        v?.let { RecordType.valueOf(it) }

    @TypeConverter fun phraseCategoryToString(v: PhraseCategory?): String? = v?.name
    @TypeConverter fun stringToPhraseCategory(v: String?): PhraseCategory? =
        v?.let { PhraseCategory.valueOf(it) }
}
