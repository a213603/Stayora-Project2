
package com.example.lab2.data.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

class FirestoreRepository {

    private val auth = FirebaseAuth.getInstance()
    private val database = FirebaseFirestore.getInstance()

    private val collection =
        database.collection("shared_accommodations")

    // Sign in anonymously to Firebase
    fun signInAnonymously(
        onResult: (Result<String>) -> Unit
    ) {
        val currentUser = auth.currentUser

        if (currentUser != null) {
            onResult(Result.success(currentUser.uid))
            return
        }

        auth.signInAnonymously()
            .addOnSuccessListener { result ->
                val userId = result.user?.uid

                if (userId != null) {
                    onResult(Result.success(userId))
                } else {
                    onResult(
                        Result.failure(
                            Exception("Unable to get Firebase user ID.")
                        )
                    )
                }
            }
            .addOnFailureListener { exception ->
                onResult(Result.failure(exception))
            }
    }

    // Upload an accommodation to Firestore
    fun uploadStay(
        stay: CloudStay,
        onResult: (Result<String>) -> Unit
    ) {
        val userId = auth.currentUser?.uid

        if (userId == null) {
            onResult(
                Result.failure(
                    Exception("Please sign in to Firebase first.")
                )
            )
            return
        }

        val document = collection.document()

        val cloudStay = stay.copy(
            id = document.id,
            uploadedBy = userId,
            uploadedAt = System.currentTimeMillis()
        )

        document.set(cloudStay)
            .addOnSuccessListener {
                onResult(Result.success(document.id))
            }
            .addOnFailureListener { exception ->
                onResult(Result.failure(exception))
            }
    }

    // Retrieve shared accommodations from Firestore
    fun getSharedStays(
        onResult: (Result<List<CloudStay>>) -> Unit
    ) {
        collection
            .orderBy("uploadedAt", Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { snapshot ->

                val stays = snapshot.documents.mapNotNull { document ->
                    document.toObject(CloudStay::class.java)
                        ?.copy(id = document.id)
                }

                onResult(Result.success(stays))
            }
            .addOnFailureListener { exception ->
                onResult(Result.failure(exception))
            }
    }
}
