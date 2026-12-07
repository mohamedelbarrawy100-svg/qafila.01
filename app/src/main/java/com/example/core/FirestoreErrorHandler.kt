package com.example.core

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

fun handleFirestoreError(
    error: Exception,
    operationType: OperationType,
    path: String
) {
    val firestoreCode = (error as? FirebaseFirestoreException)?.code?.name ?: "NONE"
    val jsonLog = """
        |{
        |  "error": "${error.message?.replace("\"", "\\\"") ?: error.javaClass.simpleName}",
        |  "code": "$firestoreCode",
        |  "operationType": "${operationType.name.lowercase()}",
        |  "path": "$path"
        |}
    """.trimMargin()
    Log.e("FirestoreError", jsonLog, error)
}
