package com.nanzhufeng.expensecapture.ui.settings

import com.nanzhufeng.expensecapture.ui.capture.primaryCategoryPresentation
import com.nanzhufeng.expensecapture.ui.capture.secondaryCategoryPresentation
import com.nanzhufeng.expensecapture.ui.theme.forHomeCardSurfaces
import com.nanzhufeng.expensecapture.ui.common.SecondaryPageHeader
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.nanzhufeng.expensecapture.ui.common.AppButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.foundation.shape.CircleShape
import com.nanzhufeng.expensecapture.ui.theme.AppIcon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.repository.ManagedL2Category
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.common.AppAlertDialog
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.ui.common.NativeFormTextField
import com.nanzhufeng.expensecapture.ui.common.categoryAccent
import com.nanzhufeng.expensecapture.ui.capture.FlatIcon
import com.nanzhufeng.expensecapture.ui.capture.iconKindForCategorySummary
import com.nanzhufeng.expensecapture.viewmodel.CategoryManagerUiState

private data class CategoryEditRequest(
    val title: String,
    val initialName: String,
    val onConfirm: (String) -> Unit
)

@Composable
fun CategoryManagerScreen(
    state: CategoryManagerUiState,
    onBack: () -> Unit,
    onSelectL1: (L1Category) -> Unit,
    onAddL2: (L1Category, String) -> Unit,
    onRenameL2: (String, String) -> Unit,
    onDisableL2: (String) -> Unit,
    onRestoreDefaults: () -> Unit,
    onClearMessage: () -> Unit,
    onAddL1: (String) -> Unit,
    onRenameL1: (L1Category, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    val surfaces = colors.forHomeCardSurfaces()
    BackHandler(onBack = onBack)
    var editRequest by remember { mutableStateOf<CategoryEditRequest?>(null) }
    val groups = state.groups.ifEmpty { state.enabledGroups }
    val selectedGroup = state.selectedGroup ?: groups.firstOrNull()
    val selectedL1 = selectedGroup?.l1 ?: state.selectedL1

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SecondaryPageHeader(
            title = "管理分类",
            onBack = onBack,
            trailingContent = {
                IconButton(onClick = onRestoreDefaults, modifier = Modifier.size(48.dp).clip(CircleShape)) {
                    AppIcon(Icons.Rounded.Restore, contentDescription = "恢复默认", tint = colors.textPrimary)
                }
            }
        )

        state.message?.let { message ->
            Text(
                text = message,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SuishoujiColors.MossGreen.copy(alpha = 0.09f))
                    .clickable(onClick = onClearMessage)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = SuishoujiColors.MossGreen,
                fontWeight = FontWeight.SemiBold
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { editRequest = CategoryEditRequest("新增一级分类", "", onAddL1) }) {
                Text("新增一级")
            }
            OutlinedButton(enabled = selectedGroup != null, onClick = {
                editRequest = CategoryEditRequest("修改一级分类", selectedGroup?.label.orEmpty()) { onRenameL1(selectedL1, it) }
            }) { Text("修改一级") }
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .width(86.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .background(surfaces.surfaceRaised)
                    .padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(groups, key = { it.l1.name }) { group ->
                    val selected = group.l1 == selectedL1
                    val presentation = primaryCategoryPresentation(group)
                    val accent = colors.readableAccent(categoryAccent(group.l1))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) accent.copy(alpha = 0.07f) else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable { onSelectL1(group.l1) }
                            .padding(vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        FlatIcon(
                            kind = presentation.icon,
                            color = accent,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            presentation.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        selectedGroup?.label ?: "分类",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = {
                            editRequest = CategoryEditRequest("新增二级分类", "") { name -> onAddL2(selectedL1, name) }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = categoryAccent(selectedL1), contentColor = androidx.compose.ui.graphics.Color.White)
                    ) {
                        Text("新增二级")
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(selectedGroup?.l2Options.orEmpty(), key = { it.key }) { item ->
                        L2CategoryRow(
                            item = item,
                            l1 = selectedL1,
                            accent = colors.readableAccent(categoryAccent(selectedL1)),
                            onRename = {
                                editRequest = CategoryEditRequest("修改二级分类", item.name) { name -> onRenameL2(item.key, name) }
                            },
                            onDisable = { onDisableL2(item.key) }
                        )
                    }
                }
            }
        }
    }

    editRequest?.let { request ->
        CategoryEditDialog(
            request = request,
            onDismiss = { editRequest = null },
            onDone = { value ->
                request.onConfirm(value)
                editRequest = null
            }
        )
    }
}

@Composable
private fun L2CategoryRow(
    item: ManagedL2Category,
    l1: L1Category,
    accent: androidx.compose.ui.graphics.Color,
    onRename: () -> Unit,
    onDisable: () -> Unit
) {
    val surfaces = LocalAppSkinTokens.current.forHomeCardSurfaces()
    val presentation = secondaryCategoryPresentation(l1, item.name)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(surfaces.surface.copy(alpha = if (item.enabled) 1f else 0.45f))
            .border(1.dp, surfaces.divider.copy(alpha = 0.62f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FlatIcon(presentation.icon, accent, Modifier.size(28.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(presentation.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
            Text(if (item.builtIn) "默认" else "自定", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!item.enabled) {
                Text("已删除，不再出现在记一笔选项", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        TextButton(onClick = onRename, enabled = item.enabled) {
            Text("改名")
        }
        TextButton(onClick = onDisable, enabled = item.enabled) {
            Text("删除")
        }
    }
}

@Composable
private fun CategoryEditDialog(
    request: CategoryEditRequest,
    onDismiss: () -> Unit,
    onDone: (String) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    var text by remember(request) { mutableStateOf(request.initialName) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.modalSurface,
        title = { Text(request.title) },
        text = {
            NativeFormTextField(
                label = "分类名称",
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onDone(text) }) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
