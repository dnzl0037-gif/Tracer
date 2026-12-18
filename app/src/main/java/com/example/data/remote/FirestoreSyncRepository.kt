package com.example.data.remote

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.ConsentEntity
import com.example.data.local.DailyReviewEntity
import com.example.data.local.SettingEntity
import com.example.data.local.TradeEntity
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class CloudTradeDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val accountId: String = "",
    val instrument: String = "",
    val side: String = "LONG",
    val entryPrice: Double = 0.0,
    val exitPrice: Double? = null,
    val stopLoss: Double? = null,
    val takeProfit: Double? = null,
    val size: Double = 0.0,
    val fees: Double = 0.0,
    val swap: Double = 0.0,
    val strategy: String? = null,
    val mistakeTags: List<String> = emptyList(),
    val setupTags: List<String> = emptyList(),
    val emotion: Long = 3L,
    val confidence: Long = 3L,
    val followedPlan: Boolean = true,
    val checklistScore: Long? = null,
    val notes: String? = null,
    val rMultiple: Double? = null,
    val pnl: Double? = null,
    val openedAtEpochMs: Long = 0L,
    val closedAtEpochMs: Long? = null,
    val demo: Boolean = false,
    val deletedAtEpochMs: Long? = null,
    val clientUpdatedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    suspend fun upsertProfile(displayName: String, email: String?, planTier: String): Result<Unit> {
        var path = "users/unauthenticated/profile/main"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("profile").document("main")
            path = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to displayName.take(80).ifBlank { "Trader" },
                    "planTier" to planTier,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (!email.isNullOrBlank()) updates["email"] = email.take(160)
                ref.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.take(80).ifBlank { "Trader" },
                    "email" to email?.take(160),
                    "planTier" to planTier,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncConsent(consent: ConsentEntity): Result<Unit> {
        var path = "users/unauthenticated/consents/${consent.id}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("consents").document(consent.id)
            path = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "version" to consent.version.take(24),
                        "acceptedAtEpochMs" to consent.acceptedAtMs,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "document" to consent.document.take(60),
                        "version" to consent.version.take(24),
                        "acceptedAtEpochMs" to consent.acceptedAtMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushAccount(account: AccountEntity): Result<Unit> {
        var path = "users/unauthenticated/accounts/${account.id}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("accounts").document(account.id)
            path = ref.path
            val snap = ref.get().await()
            val mutableFields = mutableMapOf<String, Any?>(
                "name" to account.name.take(60),
                "accountType" to account.type,
                "currency" to account.currency.take(6),
                "startingBalance" to account.startingBalance,
                "colorHex" to account.colorHex.take(16),
                "archived" to account.archived,
                "propProfitTarget" to account.propProfitTarget,
                "propMaxDailyLoss" to account.propMaxDailyLoss,
                "propMaxTotalDrawdown" to account.propMaxTotalDrawdown,
                "deletedAtEpochMs" to account.deletedAtMs,
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as MutableMap<String, Any>

            if (snap.exists()) {
                ref.update(mutableFields).await()
            } else {
                mutableFields["userId"] = uid
                mutableFields["createdAt"] = FieldValue.serverTimestamp()
                ref.set(mutableFields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushTrade(trade: TradeEntity): Result<Unit> {
        var path = "users/unauthenticated/trades/${trade.id}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("trades").document(trade.id)
            path = ref.path
            val mistakes = trade.mistakeTagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(10)
            val setups = trade.setupTagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(10)

            val mutableFields = mutableMapOf<String, Any?>(
                "accountId" to trade.accountId,
                "instrument" to trade.instrument.take(24),
                "side" to trade.side,
                "entryPrice" to trade.entryPrice,
                "exitPrice" to trade.exitPrice,
                "stopLoss" to trade.stopLoss,
                "takeProfit" to trade.takeProfit,
                "size" to trade.size.coerceAtLeast(0.0),
                "fees" to trade.fees,
                "swap" to trade.swap,
                "strategy" to trade.strategy?.take(60),
                "mistakeTags" to mistakes,
                "setupTags" to setups,
                "emotion" to trade.emotion.coerceIn(1, 5),
                "confidence" to trade.confidence.coerceIn(1, 5),
                "followedPlan" to trade.followedPlan,
                "checklistScore" to trade.checklistScore?.coerceIn(0, 100),
                "notes" to trade.notes.take(4000).ifBlank { null },
                "rMultiple" to trade.rMultiple,
                "pnl" to trade.pnl,
                "openedAtEpochMs" to trade.openedAtMs,
                "closedAtEpochMs" to trade.closedAtMs,
                "demo" to trade.demo,
                "deletedAtEpochMs" to trade.deletedAtMs,
                "clientUpdatedAtMs" to trade.updatedAtMs,
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as MutableMap<String, Any>

            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(mutableFields).await()
            } else {
                mutableFields["userId"] = uid
                mutableFields["createdAt"] = FieldValue.serverTimestamp()
                ref.set(mutableFields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushDailyReview(review: DailyReviewEntity): Result<Unit> {
        var path = "users/unauthenticated/dailyReviews/${review.id}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("dailyReviews").document(review.id)
            path = ref.path
            val snap = ref.get().await()
            val mutableFields = mutableMapOf<String, Any?>(
                "dateKey" to review.dateKey,
                "followedPlan" to review.followedPlan,
                "biggestMistake" to review.biggestMistake.take(500),
                "tomorrowNote" to review.tomorrowNote.take(500),
                "promptId" to review.promptId.take(64),
                "promptAnswer" to review.promptAnswer.take(2000).ifBlank { null },
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as MutableMap<String, Any>
            if (snap.exists()) {
                ref.update(mutableFields).await()
            } else {
                mutableFields["userId"] = uid
                mutableFields["createdAt"] = FieldValue.serverTimestamp()
                ref.set(mutableFields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushSetting(setting: SettingEntity): Result<Unit> {
        var path = "users/unauthenticated/settings/${setting.key}"
        return try {
            val uid = requireUserId()
            val safeKey = setting.key.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
            val ref = db.collection("users").document(uid).collection("settings").document(safeKey)
            path = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "value" to setting.value.take(4000),
                        "clientUpdatedAtMs" to setting.updatedAtMs,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "value" to setting.value.take(4000),
                        "clientUpdatedAtMs" to setting.updatedAtMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pullTrades(): Result<List<TradeEntity>> {
        var path = "users/unauthenticated/trades"
        return try {
            val uid = requireUserId()
            path = "users/$uid/trades"
            val snap = db.collection("users").document(uid).collection("trades").get().await()
            val docs = snap.toObjects(CloudTradeDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val mapped = docs.map { d ->
                TradeEntity(
                    id = d.id,
                    accountId = d.accountId,
                    instrument = d.instrument,
                    side = d.side,
                    entryPrice = d.entryPrice,
                    exitPrice = d.exitPrice,
                    stopLoss = d.stopLoss,
                    takeProfit = d.takeProfit,
                    size = d.size,
                    fees = d.fees,
                    swap = d.swap,
                    strategy = d.strategy,
                    mistakeTagsCsv = d.mistakeTags.joinToString(", "),
                    setupTagsCsv = d.setupTags.joinToString(", "),
                    emotion = d.emotion.toInt(),
                    confidence = d.confidence.toInt(),
                    followedPlan = d.followedPlan,
                    checklistScore = d.checklistScore?.toInt(),
                    notes = d.notes.orEmpty(),
                    rMultiple = d.rMultiple,
                    pnl = d.pnl,
                    openedAtMs = d.openedAtEpochMs,
                    closedAtMs = d.closedAtEpochMs,
                    updatedAtMs = d.clientUpdatedAtMs,
                    deletedAtMs = d.deletedAtEpochMs,
                    demo = d.demo,
                )
            }
            Result.success(mapped)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllCloudUserData(): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val userDoc = db.collection("users").document(uid)
            val subCollections = listOf("trades", "accounts", "dailyReviews", "consents", "settings", "profile")
            for (col in subCollections) {
                val snap = userDoc.collection(col).get().await()
                for (doc in snap.documents) {
                    doc.reference.delete().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
