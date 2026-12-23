package com.example.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore

object FirebaseProvider {
    private const val APP_NAME = "maidaan_live_app"
    private const val DATABASE_ID = "ai-studio-89cdf083-0713-4372-bf55-8d4961eda5b4"

    @Volatile
    private var firestoreInstance: FirebaseFirestore? = null

    fun getFirestore(context: Context): FirebaseFirestore {
        firestoreInstance?.let { return it }
        synchronized(this) {
            firestoreInstance?.let { return it }
            val appContext = context.applicationContext
            val options = FirebaseOptions.Builder()
                .setApiKey("AIzaSyCTYj9z2lJPWqDn7EzpdZ-d_-65TZDjTWY")
                .setApplicationId("1:695660635457:web:e440120f8e3b6f9c62edc0")
                .setProjectId("hip-bolt-93zd3")
                .setStorageBucket("hip-bolt-93zd3.firebasestorage.app")
                .setGcmSenderId("695660635457")
                .build()

            val existingApp = FirebaseApp.getApps(appContext).firstOrNull { it.name == APP_NAME }
                ?: FirebaseApp.getApps(appContext).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }

            val firebaseApp = existingApp ?: try {
                FirebaseApp.initializeApp(appContext, options, APP_NAME)
            } catch (_: IllegalStateException) {
                FirebaseApp.getInstance(APP_NAME)
            }

            return FirebaseFirestore.getInstance(firebaseApp, DATABASE_ID).also {
                firestoreInstance = it
            }
        }
    }
}
