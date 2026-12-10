package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.remote.PaymentConfig
import com.example.data.remote.VipPaymentRequest
import com.example.data.remote.VipPlan
import com.example.domain.PredictorEngine
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCockpitColors
import com.example.ui.viewmodel.AviatorUiState

@Composable
fun VipAccessScreen(
    uiState: AviatorUiState,
    onApproveRequest: (VipPaymentRequest) -> Unit,
    onRejectRequest: (VipPaymentRequest) -> Unit,
    onSaveAdminPaymentConfig: (String, String, String, Long, Long) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cockpitColors = LocalCockpitColors.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val config = uiState.paymentConfig
    var copiedNumber by remember { mutableStateOf(false) }
    var isSigningInCloud by remember { mutableStateOf(false) }
    var cloudSignInError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Owner Access & VIP",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${uiState.currentUserEmail} • ${if (uiState.isCloudConnected) "Cloud Synced" else "Direct Mode (No Sign-In)"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (uiState.isCloudConnected) {
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Disconnect cloud account",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Owner VIP Status Card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = cockpitColors.highTier.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, cockpitColors.highTier.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vip_status_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WorkspacePremium,
                        contentDescription = null,
                        tint = cockpitColors.highTier,
                        modifier = Modifier.size(34.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "OWNER VIP ACTIVE",
                            style = MaterialTheme.typography.titleLarge,
                            color = cockpitColors.highTier
                        )
                        Text(
                            text = "Personal access unlocked without sign-in. Stratosphere signals, Live Auto-Pulse, Real-Time Analytics & SHA-512 Verifier are all active.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Mobile Money Deposit Info Reference
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cockpitColors.telemetryCyan.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Mobile Money Deposit Details",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = cockpitColors.cardElevated,
                        border = BorderStroke(1.dp, cockpitColors.telemetryCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${config.depositNetwork} • ${PredictorEngine.formatUgx(config.monthlyPriceUgx.toDouble())}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cockpitColors.telemetryCyan
                                )
                                Text(
                                    text = config.depositNumber,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.testTag("deposit_number_text")
                                )
                                Text(
                                    text = config.accountName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            FilledTonalButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(config.depositNumber))
                                    copiedNumber = true
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("copy_deposit_number_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (copiedNumber) "Copied" else "Copy")
                            }
                        }
                    }
                }
            }

            uiState.vipActionMessage?.let { msg ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (uiState.vipActionIsError) cockpitColors.flightTrailGlow else cockpitColors.hitPositiveSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (uiState.vipActionIsError) cockpitColors.flightTrail else cockpitColors.hitPositive,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (!uiState.isCloudConnected) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_cloud_sync_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.CloudSync,
                                contentDescription = null,
                                tint = cockpitColors.telemetryCyan,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Cloud Admin Sync (Optional)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Text(
                            text = "You can use the full app without signing in. Connect ${uiState.currentUserEmail} via Google only if you want to manage remote Firestore VIP deposits.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        cloudSignInError?.let { err ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = cockpitColors.flightTrailGlow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = cockpitColors.flightTrail,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = {
                                isSigningInCloud = true
                                cloudSignInError = null
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = { isSigningInCloud = false },
                                    onAuthError = { msg ->
                                        isSigningInCloud = false
                                        cloudSignInError = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = { isSigningInCloud = false }
                                )
                            },
                            enabled = !isSigningInCloud,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("connect_owner_cloud_button")
                        ) {
                            if (isSigningInCloud) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Connecting…")
                            } else {
                                Text("Sign in with Google")
                            }
                        }
                    }
                }
            } else if (uiState.isAdminUser) {
                OwnerAdminConsole(
                    config = config,
                    allRequests = uiState.adminAllRequests,
                    onApprove = onApproveRequest,
                    onReject = onRejectRequest,
                    onSaveConfig = onSaveAdminPaymentConfig
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun OwnerAdminConsole(
    config: PaymentConfig,
    allRequests: List<VipPaymentRequest>,
    onApprove: (VipPaymentRequest) -> Unit,
    onReject: (VipPaymentRequest) -> Unit,
    onSaveConfig: (String, String, String, Long, Long) -> Unit
) {
    val cockpitColors = LocalCockpitColors.current
    var depositNumber by remember(config.depositNumber) { mutableStateOf(config.depositNumber) }
    var networkLabel by remember(config.depositNetwork) { mutableStateOf(config.depositNetwork) }
    var accountName by remember(config.accountName) { mutableStateOf(config.accountName) }
    var subscriptionFee by remember(config.monthlyPriceUgx) { mutableStateOf(config.monthlyPriceUgx.toString()) }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, cockpitColors.midTier.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("owner_admin_console")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.AdminPanelSettings,
                    contentDescription = null,
                    tint = cockpitColors.midTier,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Owner Admin Console",
                    style = MaterialTheme.typography.titleLarge,
                    color = cockpitColors.midTier
                )
            }

            Text(
                text = "Configure deposit number & approve incoming Mobile Money VIP requests.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = depositNumber,
                onValueChange = { depositNumber = it },
                label = { Text("Deposit Phone Number") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = networkLabel,
                    onValueChange = { networkLabel = it },
                    label = { Text("Network Label") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = accountName,
                    onValueChange = { accountName = it },
                    label = { Text("Account Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = subscriptionFee,
                onValueChange = { subscriptionFee = it.filter(Char::isDigit) },
                label = { Text("VIP Subscription Fee (UGX)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            FilledTonalButton(
                onClick = {
                    val fee = subscriptionFee.toLongOrNull() ?: config.monthlyPriceUgx
                    onSaveConfig(depositNumber, networkLabel, accountName, fee, fee)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("save_admin_config_button")
            ) {
                Text("Save Deposit Config")
            }

            Text(
                text = "VIP Payment Queue (${allRequests.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            if (allRequests.isEmpty()) {
                Text(
                    text = "No payment requests yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                allRequests.forEach { req ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${req.userName} (${req.userEmail})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = req.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (req.status) {
                                        "APPROVED" -> cockpitColors.hitPositive
                                        "REJECTED" -> cockpitColors.flightTrail
                                        else -> cockpitColors.highTier
                                    }
                                )
                            }
                            Text(
                                text = "${VipPlan.fromId(req.planId).title} • ${PredictorEngine.formatUgx(req.amountUgx.toDouble())} • Phone: ${req.payerPhone} • Ref: ${req.transactionRef}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (req.status == "PENDING") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onReject(req) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("reject_req_${req.id}")
                                    ) {
                                        Text("Reject")
                                    }
                                    Button(
                                        onClick = { onApprove(req) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = cockpitColors.hitPositive
                                        ),
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("approve_req_${req.id}")
                                    ) {
                                        Text("Approve VIP")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
