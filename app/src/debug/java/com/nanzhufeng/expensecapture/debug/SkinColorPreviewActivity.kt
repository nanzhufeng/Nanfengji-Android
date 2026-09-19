package com.nanzhufeng.expensecapture.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.nanzhufeng.expensecapture.ui.settings.AppSkinPickerDialog
import com.nanzhufeng.expensecapture.ui.settings.SkinPickerSettingRow
import com.nanzhufeng.expensecapture.ui.common.NativeFormTextField
import com.nanzhufeng.expensecapture.ui.analytics.DonutChart
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.cloud.CloudAuthMethod
import com.nanzhufeng.expensecapture.data.cloud.CloudSyncState
import com.nanzhufeng.expensecapture.ui.common.AppSurfaceBackground
import com.nanzhufeng.expensecapture.ui.settings.ReadyCard
import com.nanzhufeng.expensecapture.ui.theme.*

/** Synthetic account only: no coordinator, credentials, avatar download or sync calls. */
class SkinColorPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val skin = AppSkin.fromStoredId(intent.getStringExtra("skin"))
        setContent {
            var selected by remember { mutableStateOf(skin) }
            var picker by remember { mutableStateOf(false) }
            ExpenseCaptureTheme(skin = selected) {
                if (picker) AppSkinPickerDialog(selected, { selected = it }, { selected = it; picker = false }, { picker = false })
                AppSurfaceBackground {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TextButton(onClick = {}) { Text("‹ 返回设置") }
                        Text("南枫账号", style = MaterialTheme.typography.headlineSmall)
                        Text("${selected.displayName} · 隔离配色预览", style = MaterialTheme.typography.bodySmall)
                        SkinPickerSettingRow(selectedSkin = selected, onClick = { picker = true })
                        if (intent.getBooleanExtra("ledger", false)) {
                            com.nanzhufeng.expensecapture.domain.model.EventType.entries
                                .filter { it != com.nanzhufeng.expensecapture.domain.model.EventType.ABNORMAL }
                                .forEach { type ->
                                    Text(type.name, style = MaterialTheme.typography.labelSmall)
                                    com.nanzhufeng.expensecapture.ui.capture.ExpenseCard(
                                        expense = com.nanzhufeng.expensecapture.data.db.ExpenseEntity(
                                            id = type.ordinal.toLong(), amount = 1008.50,
                                            merchant = "配色样本", normalizedMerchant = "配色样本", rawText = "",
                                            l1Category = com.nanzhufeng.expensecapture.domain.model.L1Category.MEMBERSHIP,
                                            l2Category = "Apple", region = com.nanzhufeng.expensecapture.domain.model.Region.CN,
                                            timestamp = 1789629283000L,
                                            source = com.nanzhufeng.expensecapture.domain.model.SourceType.IMAGE,
                                            confidence = 1.0, eventType = type, includedInSpending = type.includedInSpending,
                                            dedupGroupId = "icon-preview-${type.name}"
                                        ), onClick = {}, onCopy = {}, onRefund = {}, onDelete = {}
                                    )
                                }
                        } else if (intent.getBooleanExtra("controls", false)) {
                            var note by remember { mutableStateOf("夜间记账") }
                            Card {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    NativeFormTextField("备注", note, { note = it })
                                    DonutChart("本月分类", 600.0, listOf("饮食" to 300.0, "出行" to 200.0, "生活" to 100.0))
                                }
                            }
                        } else ReadyCard(
                            state = CloudSyncState.Ready(
                                email = "preview@example.com", remoteRevision = 1,
                                lastSyncedAt = 1789662480000L,
                                message = "加密数据已上传并完成回读校验",
                                authMethod = CloudAuthMethod.GOOGLE, displayName = "配色预览"
                            ),
                            loadAvatar = { null }, googlePickerBusy = false, googleSignInMessage = null,
                            onManageGoogleAccount = {}, onSwitchGoogleAccount = {}, onBindPhone = {},
                            onBindGoogle = {}, phoneAuthEnabled = false, onSync = {}, onSignOut = {}
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Checkbox(checked = true, onCheckedChange = {})
                            RadioButton(selected = true, onClick = {})
                            Switch(checked = true, onCheckedChange = {})
                            Text("已保存", color = LocalAppSkinTokens.current.success)
                        }
                    }
                }
            }
        }
    }
}
