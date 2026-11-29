package com.student.qujian.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.student.qujian.core.PickupStore
import com.student.qujian.model.SmsEntry
import kotlinx.coroutines.launch

/**
 * 短信库：收纳用户手动粘贴的历史短信 / 截图文字，与系统短信互补。
 * 扫描短信时（最近 N 天 / 指定日期之前）会连同系统短信一起解析，
 * 没有短信读取权限时短信库仍可独立扫描。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsLibraryScreen(onBack: () -> Unit) {
    val entries by PickupStore.smsLibrary.collectAsState()
    val sorted = remember(entries) { entries.sortedByDescending { it.date } }
    var showAdd by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<SmsEntry?>(null) }
    var showClear by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        snackbarHost = { IosSnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp)
                    .padding(top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = Accent)
                }
                Text(
                    "短信库",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(8.dp))

            if (sorted.isEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 90.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("短信库为空，点下方按钮添加", fontSize = 15.sp, color = Subtle)
                }
            } else {
                IosCard {
                    sorted.forEachIndexed { index, entry ->
                        SmsEntryRow(entry, onDelete = { pendingDelete = entry })
                        if (index < sorted.lastIndex) IosDivider()
                    }
                }
                Spacer(Modifier.height(20.dp))
                IosCard {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .bouncyClick(onClick = { showClear = true }),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("清空短信库", fontSize = 17.sp, color = IosRed)
                    }
                }
                Spacer(Modifier.height(20.dp))
            }

            IosCard {
                IosRow(
                    title = "粘贴短信加入短信库",
                    titleColor = Accent,
                    onClick = { showAdd = true },
                    minHeight = 52.dp
                )
            }

            Text(
                "多条短信请用空行分隔。加入后回到首页点「扫描短信」，即可按最近 1/3/7 天或指定日期之前识别取件码。",
                fontSize = 13.sp,
                color = Subtle,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp)
            )
            Spacer(Modifier.height(40.dp))
        }
    }

    if (showAdd) {
        AddSmsDialog(
            onDismiss = { showAdd = false },
            onAdd = { text ->
                val blocks = text.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotEmpty() }
                val added = PickupStore.addSmsEntries(blocks)
                showAdd = false
                scope.launch {
                    snackbar.showSnackbar(if (added > 0) "已加入 $added 条短信" else "未输入短信内容")
                }
            }
        )
    }

    pendingDelete?.let { entry ->
        ConfirmDialog(
            title = "删除这条短信？",
            message = "删除后无法恢复",
            onDismiss = { pendingDelete = null },
            onConfirm = {
                PickupStore.removeSmsEntry(entry.id)
                pendingDelete = null
                scope.launch { snackbar.showSnackbar("已删除短信") }
            }
        )
    }

    if (showClear) {
        ConfirmDialog(
            title = "清空短信库？",
            message = "共 ${sorted.size} 条短信，删除后无法恢复",
            onDismiss = { showClear = false },
            onConfirm = {
                PickupStore.clearSmsLibrary()
                showClear = false
                scope.launch { snackbar.showSnackbar("短信库已清空") }
            }
        )
    }
}

@Composable
private fun SmsEntryRow(entry: SmsEntry, onDelete: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 74.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                entry.text,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 20.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(entry.timeLabel, fontSize = 12.sp, color = Subtle)
        }
        Spacer(Modifier.width(10.dp))
        TextButton(onClick = onDelete) {
            Text("删除", fontSize = 14.sp, color = IosRed)
        }
    }
}

@Composable
private fun AddSmsDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(20.dp)
        ) {
            Text("加入短信库", fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(6.dp))
            Text("粘贴短信内容，多条请用空行分隔", fontSize = 13.sp, color = Subtle)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("取件短信 ...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                shape = RoundedCornerShape(10.dp),
                maxLines = 12
            )
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("取消", color = Subtle) }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = { onAdd(text) }) {
                    Text("加入", color = Accent, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(8.dp))
            Text(message, fontSize = 14.sp, color = Subtle, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly) {
                TextButton(onClick = onDismiss) { Text("取消", fontSize = 16.sp, color = Subtle) }
                TextButton(onClick = onConfirm) {
                    Text("确定", fontSize = 16.sp, color = IosRed, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
