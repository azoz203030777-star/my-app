package net.vip.accounts.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import net.vip.accounts.AppContainer
import net.vip.accounts.R
import net.vip.accounts.data.RecentRow
import net.vip.accounts.domain.CurrencySummary
import net.vip.accounts.domain.TxLabels
import net.vip.accounts.domain.TxType

@Composable
fun HomeScreen(
    c: AppContainer, padding: PaddingValues,
    onAdd: (TxType) -> Unit, onOpenAccount: (Long) -> Unit, onAccounts: () -> Unit,
) {
    val vm: HomeVM = viewModel(factory = vmFactory { HomeVM(c) })
    val s by vm.state.collectAsStateWithLifecycle()
    var showAddAccount by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 96.dp),
    ) {
        item {
            Image(painterResource(R.drawable.vip_logo), null, Modifier.fillMaxWidth().height(96.dp), contentScale = ContentScale.Fit)
        }
        if (s.loaded && s.summaries.isEmpty()) {
            item { EmptyState("لا توجد حسابات أو عمليات حتى الآن.\nاضغط «إضافة حساب» ثم سجّل أول عملية.") }
        }
        items(s.summaries, key = { it.currencyCode }) { sm -> CurrencyCard(sm, s.currencies[sm.currencyCode], s.todayIncome[sm.currencyCode], s.todayExpense[sm.currencyCode]) }

        item { SectionTitle("إجراءات سريعة") }
        item {
            val actions = listOf(
                "استلام مبلغ" to { onAdd(TxType.RECEIPT) }, "دفع مبلغ" to { onAdd(TxType.PAYMENT) },
                "تسجيل إيراد" to { onAdd(TxType.INCOME) }, "تسجيل مصروف" to { onAdd(TxType.EXPENSE) },
                "إضافة حساب" to { showAddAccount = true }, "الحسابات (${s.accountCount})" to onAccounts,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                actions.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEachIndexed { i, (label, act) ->
                            val primary = label == "استلام مبلغ" || label == "دفع مبلغ"
                            if (primary) Button(act, Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(12.dp)) { Text(label) }
                            else OutlinedButton(act, Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Vip.Black)) { Text(label) }
                        }
                    }
                }
            }
        }

        item { SectionTitle("آخر العمليات") }
        if (s.recent.isEmpty()) item { EmptyState("لا توجد عمليات حتى الآن") }
        items(s.recent, key = { it.id }) { r ->
            RecentItem(r, s.currencies[r.currencyCode], onClick = { r.accountId?.let(onOpenAccount) })
            HorizontalDivider(color = Vip.GreyLine)
        }
    }

    if (showAddAccount) AddAccountDialog(c, onDismiss = { showAddAccount = false }, onCreated = { showAddAccount = false; onOpenAccount(it) })
}

@Composable
private fun CurrencyCard(sm: CurrencySummary, cur: net.vip.accounts.data.CurrencyEntity?, inc: Long?, exp: Long?) {
    Spacer(Modifier.height(12.dp))
    SoftCard {
        Text(cur?.name ?: sm.currencyCode, style = MaterialTheme.typography.titleMedium, color = Vip.GreyText)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Stat("الصندوق", money(sm.cash, cur), Vip.Black)
            Stat("لنا ▲", money(sm.owedToUs, cur), Vip.Positive)
            Stat("علينا ▼", money(sm.weOwe, cur), Vip.Negative)
        }
        HorizontalDivider(Modifier.padding(vertical = 12.dp), color = Vip.GreyLine)
        Text("إجمالي الأموال (الصندوق + لنا − علينا)", color = Vip.GreyText, style = MaterialTheme.typography.labelMedium)
        Text(money(sm.totalMoney, cur), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
            color = if (sm.totalMoney >= 0) Vip.Black else Vip.Negative)
        Text("${sm.accountsOwingUs} حساب مدين لنا · ${sm.accountsWeOwe} حساب نحن مدينون له",
            color = Vip.GreyText, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
        if ((inc ?: 0) != 0L || (exp ?: 0) != 0L)
            Text("اليوم: إيرادات ${money(inc ?: 0, cur)} · مصروفات ${money(exp ?: 0, cur)}",
                color = Vip.GreyText, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun Stat(label: String, value: String, color: Color) {
    Column {
        Text(label, color = Vip.GreyText, style = MaterialTheme.typography.labelMedium)
        Text(value, color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun RecentItem(r: RecentRow, cur: net.vip.accounts.data.CurrencyEntity?, onClick: () -> Unit) {
    val type = TxType.fromCode(r.type)
    val delta = if (r.accountName != null) r.accountDelta else r.cashDelta
    // الاتجاه: ▲ أخضر عند نقص رصيد الحساب (دين لنا) أو دخول نقد لعملية بلا حساب
    val up = if (r.accountName != null) delta < 0 else delta > 0
    val col = if (delta == 0L) Vip.GreyText else if (up) Vip.Positive else Vip.Negative
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (delta == 0L) "●" else if (up) "▲" else "▼", color = col, modifier = Modifier.width(24.dp))
        Column(Modifier.weight(1f)) {
            Text(r.accountName ?: TxLabels.label(type, r.reversalOfUuid != null), fontWeight = FontWeight.SemiBold)
            Text(
                buildString {
                    if (r.accountName != null) append(TxLabels.label(type, r.reversalOfUuid != null)).append(" · ")
                    append(fmtDate(r.occurredAt)); r.details?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
                },
                color = Vip.GreyText, style = MaterialTheme.typography.labelMedium, maxLines = 1,
            )
        }
        Text(money(r.amountMinor, cur), color = col, fontWeight = FontWeight.Bold)
    }
}
