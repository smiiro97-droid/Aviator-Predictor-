package com.example.data.remote

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class VipRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observePaymentConfig(): Flow<PaymentConfig> = flow {
        val uid = requireUserId()
        val path = "app_config/vip_payment"
        emitAll(
            db.collection("app_config").document("vip_payment")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            PaymentConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: PaymentConfig()
                    } else {
                        PaymentConfig()
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserEntitlement(userId: String): Flow<VipEntitlement?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "vip_entitlements/$userId"
        emitAll(
            db.collection("vip_entitlements").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            VipEntitlement::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserRequests(userId: String): Flow<List<VipPaymentRequest>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "vip_requests"
        emitAll(
            db.collection("vip_requests")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VipPaymentRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllRequestsForAdmin(): Flow<List<VipPaymentRequest>> = flow {
        val uid = requireUserId()
        val path = "vip_requests"
        emitAll(
            db.collection("vip_requests")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VipPaymentRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun submitVipRequest(
        plan: VipPlan,
        amountUgx: Long,
        depositNumber: String,
        payerPhone: String,
        transactionRef: String
    ): Result<Unit> {
        var docPath = "vip_requests"
        return try {
            val user = auth.currentUser
                ?: throw IllegalStateException("User must be signed in with Google.")
            val uid = user.uid
            val email = (user.email ?: "user@example.com").take(150)
            val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Pilot").take(100)

            val cleanPhone = payerPhone.trim()
            val cleanRef = transactionRef.trim()
            val cleanDeposit = depositNumber.trim()

            require(cleanPhone.length in 7..24) { "Enter a valid phone number (7–24 characters)." }
            require(cleanRef.length in 4..60) { "Enter a valid transaction ID (4–60 characters)." }
            require(cleanDeposit.length in 7..24) { "Invalid deposit number." }
            require(amountUgx in 1_000L..20_000_000L) { "Amount out of bounds." }

            val docRef = db.collection("vip_requests").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "userEmail" to email,
                "userName" to displayName,
                "planId" to plan.id,
                "amountUgx" to amountUgx,
                "depositNumber" to cleanDeposit,
                "payerPhone" to cleanPhone,
                "transactionRef" to cleanRef,
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun savePaymentConfig(
        depositNumber: String,
        depositNetwork: String,
        accountName: String,
        weeklyPriceUgx: Long,
        monthlyPriceUgx: Long
    ): Result<Unit> {
        val docPath = "app_config/vip_payment"
        return try {
            requireUserId()
            val cleanNumber = depositNumber.trim()
            val cleanNetwork = depositNetwork.trim()
            val cleanAccount = accountName.trim()

            require(cleanNumber.length in 7..24) { "Deposit number must be 7–24 characters." }
            require(cleanNetwork.length in 2..60) { "Network label must be 2–60 characters." }
            require(cleanAccount.length in 2..60) { "Account name must be 2–60 characters." }
            require(weeklyPriceUgx in 1_000L..10_000_000L) { "Weekly price out of bounds." }
            require(monthlyPriceUgx in 1_000L..20_000_000L) { "Monthly price out of bounds." }

            val payload = mapOf(
                "depositNumber" to cleanNumber,
                "depositNetwork" to cleanNetwork,
                "accountName" to cleanAccount,
                "weeklyPriceUgx" to weeklyPriceUgx,
                "monthlyPriceUgx" to monthlyPriceUgx,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("app_config").document("vip_payment").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun approveVipRequest(request: VipPaymentRequest): Result<Unit> {
        val reqPath = "vip_requests/${request.id}"
        return try {
            val adminEmail = auth.currentUser?.email ?: ADMIN_EMAIL
            requireUserId()
            require(request.id.isNotBlank() && request.userId.isNotBlank()) { "Invalid request." }

            val plan = VipPlan.fromId(request.planId)
            val expiresAt = System.currentTimeMillis() + plan.durationDays * 86_400_000L

            val entDoc = db.collection("vip_entitlements").document(request.userId)
            val existingEnt = entDoc.get().await()

            val batch = db.batch()
            batch.update(
                db.collection("vip_requests").document(request.id),
                mapOf(
                    "status" to "APPROVED",
                    "adminNote" to "Approved via $adminEmail",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (existingEnt.exists()) {
                batch.update(
                    entDoc,
                    mapOf(
                        "userEmail" to request.userEmail.take(150),
                        "tier" to "VIP",
                        "planId" to plan.id,
                        "status" to "ACTIVE",
                        "expiresAtMillis" to expiresAt,
                        "grantedBy" to adminEmail.take(150),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    entDoc,
                    mapOf(
                        "userId" to request.userId,
                        "userEmail" to request.userEmail.take(150),
                        "tier" to "VIP",
                        "planId" to plan.id,
                        "status" to "ACTIVE",
                        "expiresAtMillis" to expiresAt,
                        "grantedBy" to adminEmail.take(150),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, reqPath)
            Result.failure(e)
        }
    }

    suspend fun rejectVipRequest(request: VipPaymentRequest, reason: String = "Deposit not verified"): Result<Unit> {
        val reqPath = "vip_requests/${request.id}"
        return try {
            requireUserId()
            require(request.id.isNotBlank()) { "Invalid request ID." }
            db.collection("vip_requests").document(request.id)
                .update(
                    mapOf(
                        "status" to "REJECTED",
                        "adminNote" to reason.take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqPath)
            Result.failure(e)
        }
    }
}
