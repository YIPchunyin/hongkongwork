package com.suishouhk.app

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale

private val incomeShiftOptions = listOf("早班", "晚班", "半工", "日班", "补贴")
private val incomeIndustryOptions = listOf("地盘", "酒楼", "补贴")
private val incomeCompanyOptions = listOf("国益", "煌府", "益哥")

@Composable
internal fun IncomeSheetContent(
    edit: IncomeItem?,
    items: List<IncomeItem>,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }

    var mode by remember { mutableStateOf(if (edit != null) "form" else "template") }
    var quickDate by remember { mutableStateOf(edit?.day ?: todayString()) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var quickRecords by remember { mutableStateOf<List<IncomeItem>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    var formShift by remember { mutableStateOf(edit?.shift?.ifEmpty { "早班" } ?: "早班") }
    var formDate by remember { mutableStateOf(edit?.day ?: todayString()) }
    var formAmount by remember { mutableStateOf(edit?.let { decimalText(it.amount) } ?: "") }
    var formHours by remember { mutableStateOf(edit?.let { if (it.hours > 0) decimalText(it.hours) else "" } ?: "") }
    var formIndustry by remember { mutableStateOf(edit?.industry?.ifEmpty { "地盘" } ?: "地盘") }
    var formCompany by remember { mutableStateOf(edit?.company?.ifEmpty { "国益" } ?: "国益") }
    var formNote by remember { mutableStateOf(edit?.note ?: "") }

    val patterns = remember(items) { buildIncomePatterns(items) }

    fun toast(msg: String) {
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    // 选中日期当天已有记录（模板页显示「已记」）
    LaunchedEffect(quickDate, items) {
        val parts = quickDate.split("-")
        if (parts.size < 3) {
            quickRecords = emptyList()
            return@LaunchedEffect
        }
        val y = parts[0].toIntOrNull()
        val m = parts[1].toIntOrNull()
        if (y == null || m == null) {
            quickRecords = emptyList()
            return@LaunchedEffect
        }
        val sameMonthItems = items.filter { it.day == quickDate }
        if (sameMonthItems.isNotEmpty()) {
            quickRecords = sameMonthItems
            return@LaunchedEffect
        }
        // 先看本地缓存；该年还没同步过才去拉服务器
        val local = withContext(Dispatchers.IO) { loadLocalIncome(context, y, m, null) }
        if (local != null) {
            quickRecords = local.items.filter { it.day == quickDate }
            return@LaunchedEffect
        }
        val ok = withContext(Dispatchers.IO) { syncIncomeYear(context, y) }
        if (ok) {
            val fresh = withContext(Dispatchers.IO) { loadLocalIncome(context, y, m, null) }
            quickRecords = fresh?.items?.filter { it.day == quickDate } ?: emptyList()
        } else {
            quickRecords = emptyList()
        }
    }

    fun switchMode(newMode: String) {
        if (busy) return
        if (newMode == "form" && mode == "template") {
            formDate = quickDate
        }
        if (newMode == "template") {
            selected = emptySet()
        }
        mode = newMode
    }

    fun savePatterns(list: List<IncomePattern>) {
        if (busy || list.isEmpty()) return
        busy = true
        scope.launch {
            var err: String? = null
            for (p in list) {
                val item = IncomeItem(
                    id = "",
                    date = quickDate,
                    amount = p.amount,
                    note = "",
                    shift = p.shift,
                    hours = p.hours,
                    industry = p.industry,
                    company = p.company
                )
                val e = withContext(Dispatchers.IO) { saveIncomeRecord(context, item, null) }
                if (e != null) {
                    err = e
                    break
                }
            }
            busy = false
            if (err == null) {
                onSaved("已添加 ${list.size} 条 · ${dateLabel(quickDate)}")
            } else {
                toast(err)
            }
        }
    }

    fun saveOne(pattern: IncomePattern) {
        if (busy) return
        savePatterns(listOf(pattern))
    }

    fun saveForm() {
        if (busy) return
        val amount = formAmount.trim().toDoubleOrNull()
        if (formDate.isBlank() || amount == null) {
            toast("请填写日期和金额")
            return
        }
        val hours = formHours.trim().toDoubleOrNull() ?: 0.0
        busy = true
        scope.launch {
            val item = IncomeItem(
                id = edit?.id ?: "",
                date = formDate,
                amount = amount,
                note = formNote.trim(),
                shift = formShift,
                hours = hours,
                industry = formIndustry,
                company = formCompany
            )
            val e = withContext(Dispatchers.IO) { saveIncomeRecord(context, item, edit?.id) }
            busy = false
            if (e == null) onSaved("已保存") else toast(e)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 22.dp)
    ) {
        // 标题栏
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(26.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(BrandEmerald),
                contentAlignment = Alignment.Center
            ) {
                Text("+", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                if (edit != null) "编辑收入" else "新增收入",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = "关闭", tint = Color(0xFF94A3B8))
            }
        }

        if (edit == null) {
            // 两个分段
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF1F5F9))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SegmentTab(
                    text = "📋 模板补记",
                    selected = mode == "template",
                    modifier = Modifier.weight(1f),
                    onClick = { switchMode("template") }
                )
                SegmentTab(
                    text = "✏️ 新类型",
                    selected = mode == "form",
                    modifier = Modifier.weight(1f),
                    onClick = { switchMode("form") }
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        if (mode == "template" && edit == null) {
            TemplatePanel(
                quickDate = quickDate,
                quickRecords = quickRecords,
                patterns = patterns,
                selected = selected,
                busy = busy,
                onQuickDateChange = { quickDate = it },
                onToggle = { key ->
                    selected = if (selected.contains(key)) selected - key else selected + key
                },
                onAddOne = { p -> saveOne(p) },
                onClear = { selected = emptySet() },
                onSubmit = {
                    savePatterns(patterns.filter { selected.contains(it.key) })
                }
            )
        } else {
            FormPanel(
                formShift = formShift,
                formDate = formDate,
                formAmount = formAmount,
                formHours = formHours,
                formIndustry = formIndustry,
                formCompany = formCompany,
                formNote = formNote,
                edit = edit,
                busy = busy,
                onShift = { formShift = it },
                onDate = { formDate = it },
                onAmount = { formAmount = it },
                onHours = { formHours = it },
                onIndustry = { formIndustry = it },
                onCompany = { formCompany = it },
                onNote = { formNote = it },
                onSave = { saveForm() },
                onCancel = onDismiss
            )
        }
    }
}

@Composable
private fun SegmentTab(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color.White else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Ink else Color(0xFF64748B)
        )
    }
}

@Composable
private fun TemplatePanel(
    quickDate: String,
    quickRecords: List<IncomeItem>,
    patterns: List<IncomePattern>,
    selected: Set<String>,
    busy: Boolean,
    onQuickDateChange: (String) -> Unit,
    onToggle: (String) -> Unit,
    onAddOne: (IncomePattern) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit
) {
    val context = LocalContext.current
    val selectedPatterns = patterns.filter { selected.contains(it.key) }
    val selectedTotal = selectedPatterns.sumOf { it.amount }

    fun pickDate(current: String, onPick: (String) -> Unit) {
        val d = try {
            LocalDate.parse(current)
        } catch (_: Exception) {
            LocalDate.now()
        }
        DatePickerDialog(
            context,
            { _, y, m, day -> onPick(dateString(y, m + 1, day)) },
            d.year, d.monthValue - 1, d.dayOfMonth
        ).show()
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("记到哪一天", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
        Spacer(Modifier.weight(1f))
        Text(
            if (quickRecords.isEmpty()) "当天还没记录"
            else "当天已记 ${quickRecords.size} 笔 · HK$ ${moneyText(quickRecords.sumOf { it.amount })}",
            fontSize = 10.sp,
            color = Color(0xFF94A3B8)
        )
    }
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.White,
            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
            modifier = Modifier
                .weight(1f)
                .clickable { pickDate(quickDate, onQuickDateChange) }
        ) {
            Text(
                quickDate,
                fontSize = 14.sp,
                color = Ink,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFFF1F5F9)) {
            Text(
                dateLabel(quickDate),
                fontSize = 11.sp,
                color = Color(0xFF64748B),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp)
            )
        }
    }
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(0 to "今天", 1 to "昨天", 2 to "前天").forEach { (ago, label) ->
            val d = datePlusDays(-ago)
            val active = quickDate == d
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (active) Color(0xFFECFDF5) else Color.White,
                border = BorderStroke(1.dp, if (active) BrandEmerald else Color(0xFFE2E8F0)),
                modifier = Modifier.weight(1f).clickable { onQuickDateChange(d) }
            ) {
                Text(
                    label,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    color = if (active) Color(0xFF047857) else Color(0xFF475569),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp)
                )
            }
        }
    }
    Spacer(Modifier.height(10.dp))

    if (patterns.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFF8FAFC),
            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("还没有可用的工作模板", fontSize = 12.sp, color = Color(0xFF6B7280))
                Spacer(Modifier.height(4.dp))
                Text(
                    "先到「新类型」手动记一笔，之后同样的工作会出现在这里",
                    fontSize = 11.sp,
                    color = Color(0xFF94A3B8)
                )
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            patterns.chunked(3).forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowItems.forEach { p ->
                        PatternCard(
                            pattern = p,
                            selected = selected.contains(p.key),
                            recorded = quickRecords.count { incomeRecordKey(it) == p.key },
                            modifier = Modifier.weight(1f),
                            onToggle = { onToggle(p.key) },
                            onAddOne = { onAddOne(p) }
                        )
                    }
                    repeat(3 - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                if (selectedPatterns.isNotEmpty()) "已选 ${selectedPatterns.size} 条" else "点卡片直接入账",
                fontSize = 11.sp,
                color = Color(0xFF94A3B8)
            )
            Text(
                if (selectedPatterns.isNotEmpty()) "HK$ ${moneyText(selectedTotal)}" else "勾选可批量补记",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Ink
            )
        }
        if (selectedPatterns.isNotEmpty()) {
            Text(
                "取消",
                fontSize = 12.sp,
                color = Color(0xFF94A3B8),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClear)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )
            Spacer(Modifier.width(4.dp))
        }
        Button(
            onClick = onSubmit,
            enabled = selectedPatterns.isNotEmpty() && !busy,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF111827),
                contentColor = Color.White,
                disabledContainerColor = Color(0xFFF1F5F9),
                disabledContentColor = Color(0xFF94A3B8)
            )
        ) {
            Text(
                when {
                    busy -> "添加中…"
                    selectedPatterns.isNotEmpty() -> "提交 ${selectedPatterns.size} 条"
                    else -> "提交"
                },
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun PatternCard(
    pattern: IncomePattern,
    selected: Boolean,
    recorded: Int,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
    onAddOne: () -> Unit
) {
    val base = incomeCompanyColor(pattern.company)
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .height(64.dp)
            .clip(shape)
            .background(base.copy(alpha = if (selected) 0.12f else 0.05f))
            .clickable(onClick = onAddOne)
            .padding(start = 8.dp, top = 6.dp, end = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(6.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(base)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    pattern.company,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1F2937),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                "${pattern.shift} · $${moneyText(pattern.amount)}" +
                        if (recorded > 0) " · 已记" else "",
                fontSize = 9.sp,
                lineHeight = 11.sp,
                color = if (recorded > 0) Color(0xFFD97706) else Color(0xFF94A3B8),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (selected) base else Color.White)
                .border(
                    1.5.dp,
                    if (selected) base else base.copy(alpha = 0.5f),
                    RoundedCornerShape(6.dp)
                )
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = "取消选择",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun FormPanel(
    formShift: String,
    formDate: String,
    formAmount: String,
    formHours: String,
    formIndustry: String,
    formCompany: String,
    formNote: String,
    edit: IncomeItem?,
    busy: Boolean,
    onShift: (String) -> Unit,
    onDate: (String) -> Unit,
    onAmount: (String) -> Unit,
    onHours: (String) -> Unit,
    onIndustry: (String) -> Unit,
    onCompany: (String) -> Unit,
    onNote: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current

    fun pickDate(current: String) {
        val d = try {
            LocalDate.parse(current)
        } catch (_: Exception) {
            LocalDate.now()
        }
        DatePickerDialog(
            context,
            { _, y, m, day -> onDate(dateString(y, m + 1, day)) },
            d.year, d.monthValue - 1, d.dayOfMonth
        ).show()
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SelectBox(
            label = "班次",
            value = formShift,
            options = incomeShiftOptions,
            onSelect = onShift,
            modifier = Modifier.weight(1f)
        )
        SelectBox(
            label = "日期",
            value = formDate,
            options = emptyList(),
            onSelect = {},
            onClick = { pickDate(formDate) },
            modifier = Modifier.weight(1f)
        )
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AmountField(
            label = "金额 (HK$)",
            value = formAmount,
            hint = "0.00",
            isDecimal = true,
            onValueChange = onAmount,
            modifier = Modifier.weight(1f)
        )
        AmountField(
            label = "工时 (小时)",
            value = formHours,
            hint = "选填",
            isDecimal = true,
            onValueChange = onHours,
            modifier = Modifier.weight(1f)
        )
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SelectBox(
            label = "行业",
            value = formIndustry,
            options = incomeIndustryOptions,
            onSelect = onIndustry,
            modifier = Modifier.weight(1f)
        )
        SelectBox(
            label = "公司",
            value = formCompany,
            options = incomeCompanyOptions,
            onSelect = onCompany,
            modifier = Modifier.weight(1f)
        )
    }
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        value = formNote,
        onValueChange = onNote,
        label = { Text("备注", fontSize = 12.sp) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onSave,
            enabled = !busy,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = BrandEmerald,
                contentColor = Color.White,
                disabledContainerColor = Color(0xFFB7C2D0)
            ),
            modifier = Modifier.weight(1f).height(46.dp)
        ) {
            Text(
                if (busy) "保存中…" else if (edit != null) "保存修改" else "添加记录",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFF1F5F9),
            modifier = Modifier.height(46.dp).clickable(onClick = onCancel)
        ) {
            Text(
                "取消",
                fontSize = 14.sp,
                color = Color(0xFF475569),
                modifier = Modifier.padding(horizontal = 20.dp).padding(top = 13.dp)
            )
        }
    }
}

@Composable
private fun SelectBox(
    label: String,
    value: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(label, fontSize = 12.sp, color = Color(0xFF475569))
        Spacer(Modifier.height(4.dp))
        Box {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clickable {
                            if (onClick != null) onClick() else if (options.isNotEmpty()) expanded = true
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(value, fontSize = 14.sp, color = Ink, modifier = Modifier.weight(1f))
                    if (options.isNotEmpty()) {
                        Icon(
                            Icons.Filled.ArrowDropDown,
                            contentDescription = label,
                            tint = Color(0xFF94A3B8)
                        )
                    }
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { opt ->
                    DropdownMenuItem(
                        text = { Text(opt, fontSize = 14.sp) },
                        onClick = {
                            expanded = false
                            onSelect(opt)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AmountField(
    label: String,
    value: String,
    hint: String,
    isDecimal: Boolean,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        placeholder = { Text(hint, fontSize = 13.sp, color = Color(0xFFA0AEC0)) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isDecimal) KeyboardType.Decimal else KeyboardType.Text
        ),
        modifier = modifier
    )
}
