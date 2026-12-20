package com.pickspark.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pickspark.app.AppState
import com.pickspark.app.core.NIGHTMARE_LORA_DIR

/** 是否已获得读取 Nightmare 目录所需的文件访问权限 */
fun hasLoraStorageAccess(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= 30) {
        runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
    } else {
        context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }
}

/**
 * 第一次点击 LoRA 入口时的引导弹窗：
 * 告知需要先选择文件夹，并询问使用哪款软件——
 *  - Nightmare：申请所有文件访问权限后直接扫描其固定目录
 *  - 选择自己的 LoRA 储存位置：直接打开系统文件夹选择器
 */
@Composable
fun LoraGuideHost(state: AppState) {
    if (!state.loraGuide) return
    val ps = Ps
    val ctx = LocalContext.current

    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) state.importLoraFolder(uri, openManager = true)
    }
    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (hasLoraStorageAccess(ctx)) {
            state.importLoraDirectory(NIGHTMARE_LORA_DIR, openManager = true)
        } else {
            state.toast("需要授予所有文件访问权限才能读取 Nightmare 目录", 2800)
        }
    }
    val legacyPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) {
            state.importLoraDirectory(NIGHTMARE_LORA_DIR, openManager = true)
        } else {
            state.toast("需要文件读取权限才能读取 Nightmare 目录", 2600)
        }
    }

    fun chooseNightmare() {
        state.loraGuide = false
        if (hasLoraStorageAccess(ctx)) {
            state.importLoraDirectory(NIGHTMARE_LORA_DIR, openManager = true)
            return
        }
        if (Build.VERSION.SDK_INT >= 30) {
            val ok = runCatching {
                settingsLauncher.launch(
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                )
            }.isSuccess
            if (!ok) {
                val ok2 = runCatching {
                    settingsLauncher.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }.isSuccess
                if (!ok2) state.toast("无法打开权限设置，请选择自己的 LoRA 储存位置", 2800)
            }
        } else {
            legacyPermissionLauncher.launch(
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            )
        }
    }

    fun chooseCustom() {
        state.loraGuide = false
        try {
            folderLauncher.launch(null)
        } catch (e: Exception) {
            state.toast("无法打开文件夹选择器")
        }
    }

    BackHandler { state.loraGuide = false }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (ps.dark) 0.62f else 0.44f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { state.loraGuide = false },
        contentAlignment = Alignment.Center,
    ) {
        val shape = RoundedCornerShape(26.dp)
        Column(
            Modifier
                .padding(horizontal = 20.dp)
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .shadow(24.dp, shape, ambientColor = Color.Black.copy(alpha = 0.30f), spotColor = Color.Black.copy(alpha = 0.34f))
                .clip(shape)
                .background(ps.sheetBg.copy(alpha = 1f))
                .padding(horizontal = 18.dp, vertical = 22.dp),
        ) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(Brush.linearGradient(listOf(ps.accent, ps.accentDeep))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.FolderOpen, null, tint = Color.White, modifier = Modifier.size(25.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "选择 LoRA 文件夹",
                color = ps.text,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp,
            )
            Spacer(Modifier.height(7.dp))
            Text(
                "首次使用需要先选择存放 LoRA 的文件夹，只识别 .safetensors 文件。\n请问你使用的是哪款软件？",
                color = ps.text2,
                fontSize = 13.sp,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(16.dp))

            GuideOption(
                icon = Icons.Rounded.AutoAwesome,
                iconTint = ps.accent,
                iconBg = ps.accentSoft,
                title = "Nightmare",
                sub = "自动读取 Download/Nightmare/models/_loras",
                onClick = { chooseNightmare() },
            )
            Spacer(Modifier.height(10.dp))
            GuideOption(
                icon = Icons.Rounded.FolderOpen,
                iconTint = Color(0xFFFF9F0A),
                iconBg = Color(0xFFFF9F0A).copy(alpha = 0.16f),
                title = "选择自己的 LoRA 储存位置",
                sub = "打开系统文件夹选择器，手动指定目录",
                onClick = { chooseCustom() },
            )
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(21.dp))
                    .background(ps.fill)
                    .pressClick(scaleDown = 0.97f) { state.loraGuide = false },
                contentAlignment = Alignment.Center,
            ) {
                Text("取消", color = ps.text2, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun GuideOption(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    sub: String,
    onClick: () -> Unit,
) {
    val ps = Ps
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ps.fill)
            .border(1.dp, ps.sep, shape)
            .pressClick(scaleDown = 0.975f) { onClick() }
            .semantics { contentDescription = title }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = ps.text, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Start)
            Spacer(Modifier.height(2.dp))
            Text(sub, color = ps.text3, fontSize = 11.5.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(2.dp))
        Icon(Icons.Rounded.ChevronRight, null, tint = ps.text3.copy(alpha = 0.55f), modifier = Modifier.size(17.dp))
    }
}
