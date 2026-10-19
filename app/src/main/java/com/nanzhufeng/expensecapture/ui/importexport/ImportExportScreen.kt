package com.nanzhufeng.expensecapture.ui.importexport

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import com.nanzhufeng.expensecapture.ui.common.AppButton as Button
import com.nanzhufeng.expensecapture.ui.common.AppSecondaryButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

@Composable
fun ImportExportScreen(
    onImportCsv: () -> Unit,
    onExportCsv: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("导入 / 导出", modifier = Modifier.weight(1f))
            AppSecondaryButton(onClick = onBack) {
                Text("返回")
            }
        }
        Text("导入随手记表格文件会写入本地账单；导出会保存当前账单和非消费事件。")
        Button(onClick = onImportCsv, modifier = Modifier.fillMaxWidth()) {
            Text("选择表格文件导入")
        }
        AppSecondaryButton(onClick = onExportCsv, modifier = Modifier.fillMaxWidth()) {
            Text("导出标准 CSV 文件")
        }
    }
}
