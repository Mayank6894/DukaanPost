package com.example.firebase

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val error = generateSequence(exception) { it.cause }.firstOrNull { it is FirebaseFirestoreException } as? FirebaseFirestoreException
    val code = error?.code?.name ?: exception.javaClass.simpleName
    // Avoid logging account email, UID, full document paths, or exception data.
    val message = "Firestore ${operationType.value} failed: $code"
    Log.e("FirestoreError", message)
    return message
}
