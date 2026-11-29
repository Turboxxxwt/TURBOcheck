package com.student.qujian.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 功能介绍：分模块详细说明 App 的每一项能力，从设置页进入。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureIntroScreen(onBack: () -> Unit) {
    Scaffold(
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
                    "功能介绍",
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

            IosSectionHeader("身份码快捷入口")
            IosCard {
                FeatureItem(
                    "首页一键直达",
                    "「身份码」板块提供拼多多、菜鸟驿站、微信扫一扫三个入口，点击即可打开对应取件二维码；微信扫一扫无法直接唤起时会打开微信并给出操作指引。"
                )
                IosDivider()
                FeatureItem(
                    "桌面长按入口",
                    "静态声明 + 动态注册双通道适配华为、小米、OPPO、vivo 等所有品牌安卓 ROM，长按桌面应用图标可直达拼多多、淘宝身份码与微信扫一扫。"
                )
            }

            Spacer(Modifier.height(24.dp))
            IosSectionHeader("自动识别")
            IosCard {
                FeatureItem(
                    "通知读取",
                    "开启系统通知使用权后，所有来源的取件通知都会自动解析——不设应用白名单，近邻宝、微信等来源同样识别。"
                )
                IosDivider()
                FeatureItem(
                    "短信读取",
                    "授权后通过广播 + ContentObserver 双通道监听新短信，即使国产 ROM 拦截广播也能补上取件码。"
                )
                IosDivider()
                FeatureItem(
                    "后台实时守护",
                    "开启后通过常驻通知提升进程优先级，无需打开 App 也能实时识别通知与短信；支持开机自启、回到前台自动补拉，并可一键加入电池优化白名单，提升国产 ROM 上的后台存活率。入口在设置-取件来源。"
                )
                IosDivider()
                FeatureItem(
                    "智能解析",
                    "按关键词与置信度提取取件码，自动过滤手机号、订单号、日期时间；支持拼多多/淘宝/京东/菜鸟/丰巢/近邻宝/韵达/中通/圆通/申通/顺丰等平台，三段货架码与近邻宝书名号两段码均可识别，并给出三级位置提醒。"
                )
            }

            Spacer(Modifier.height(24.dp))
            IosSectionHeader("手动获取取件码")
            IosCard {
                FeatureItem(
                    "扫描短信",
                    "顶部短信按钮可扫描最近 1 天、3 天或 7 天，也能指定某个历史日期之前一次性补扫；系统短信与短信库会一起解析并自动去重。"
                )
                IosDivider()
                FeatureItem(
                    "短信库",
                    "手动粘贴历史短信或截图文字入库，支持单条删除与清空。未授予短信权限时，短信库仍可独立扫描。"
                )
                IosDivider()
                FeatureItem(
                    "图片识别",
                    "从相册选择取件短信或取件码截图，本地 OCR 识别后批量导入；识别全程离线完成，无需联网。"
                )
                IosDivider()
                FeatureItem(
                    "导入短信",
                    "直接粘贴一条或多条短信（空行分隔），逐条解析入库，适合手动补录。"
                )
            }

            Spacer(Modifier.height(24.dp))
            IosSectionHeader("取件管理")
            IosCard {
                FeatureItem(
                    "智能分组",
                    "取件码按三级分类展示：区域（室外快递柜 / 室内货架区）→ 柜组（5号柜 / 009货架）→ 柜号层位（O12 / 2排3070），位置按数字自然排序，到件后按位置快速找到包裹。"
                )
                IosDivider()
                FeatureItem(
                    "完成与撤销",
                    "点击条目右侧的对勾即完成取件，自动归档到取件日志；底部提示条可立即撤销，误点也不怕。"
                )
                IosDivider()
                FeatureItem(
                    "长按复制",
                    "长按任意取件码即可复制到剪贴板，方便在驿站出示或粘贴到其它应用。"
                )
                IosDivider()
                FeatureItem(
                    "取件日志",
                    "完成取件的历史记录按日期分组倒序展示，长按单条可删除，也支持一键清空；新取件码会自动比对日志并提示是否曾取过。"
                )
            }

            Spacer(Modifier.height(24.dp))
            IosSectionHeader("设置与隐私")
            IosCard {
                FeatureItem(
                    "取件来源",
                    "通知读取与短信读取整合在「取件来源」中集中管理，并可直接进入短信库；各设置子页返回时都回到设置页。"
                )
                IosDivider()
                FeatureItem(
                    "更新公告与关于",
                    "版本升级后首次进入自动弹出更新公告并标注作者；关于页提供作者抖音、QQ、反馈邮箱与开源仓库入口。"
                )
                IosDivider()
                FeatureItem(
                    "纯本地存储",
                    "所有取件码、日志与短信库只保存在手机本地，无账号、不联网、不上传，清除应用数据即彻底删除。"
                )
            }

            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun FeatureItem(title: String, desc: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp)
    ) {
        Text(
            title,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = Accent
        )
        Spacer(Modifier.height(5.dp))
        Text(
            desc,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
