package net.vip.accounts.data

import androidx.room.withTransaction

/** يُنفَّذ مرة واحدة عند أول تشغيل: عملات، أنواع حسابات، تصنيفات، الصندوق الرئيسي. لا بيانات وهمية. */
object Seeder {
    suspend fun seedIfNeeded(db: AppDatabase, now: Long = System.currentTimeMillis()) = db.withTransaction {
        val ref = db.ref()
        if (ref.setting("seeded") != null) return@withTransaction
        ref.insertCurrency(CurrencyEntity("YER", "ريال يمني", "ر.ي", 0, isDefault = true))
        ref.insertCurrency(CurrencyEntity("USD", "دولار أمريكي", "$", 2))
        ref.insertCurrency(CurrencyEntity("SAR", "ريال سعودي", "ر.س", 2))
        listOf("مشترك", "موزع كروت", "وكيل", "موظف", "فني", "مورد", "صاحب محل", "حساب شخصي", "حساب شركة", "حساب آخر")
            .forEach { ref.insertAccountType(AccountTypeEntity(name = it)) }
        val income = listOf("بيع كروت", "اشتراكات الإنترنت", "تحصيل ديون", "إيرادات أخرى")
        val expense = listOf("إيجار", "كهرباء", "إنترنت", "صيانة", "معدات", "رواتب", "أجور فنيين", "نقل", "مشتريات", "مصروفات تشغيل", "مصروفات أخرى")
        income.forEachIndexed { i, n -> ref.insertCategory(CategoryEntity(uuid = "cat-income-$i", name = n, kind = "income")) }
        expense.forEachIndexed { i, n -> ref.insertCategory(CategoryEntity(uuid = "cat-expense-$i", name = n, kind = "expense")) }
        ref.insertCashBox(CashBoxEntity(uuid = "cashbox-main", name = "الصندوق الرئيسي", createdAt = now))
        ref.putSetting(SettingEntity("seeded", "1"))
    }
}
