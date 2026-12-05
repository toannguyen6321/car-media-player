package com.carmedia.player.core.model

enum class MediaType { AUDIO, VIDEO }

enum class FileOperationType { RENAME, DELETE, COPY, MOVE, MKDIR }

/** Journal states (FM, docs/03): only COMMITTED may be reflected in the library as done. */
enum class FileOperationState { PENDING, COMMITTED, FAILED }
