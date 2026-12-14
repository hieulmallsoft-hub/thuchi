package com.sothuchi.app.data

/** Starter wallets and categories for a new user, in their language. All can be renamed or removed. */
object Seed {
    private data class C(val en: String, val vi: String, val icon: String, val color: Long)

    private val expense = listOf(
        C("Food & drinks", "Ăn uống", "🍜", 0xFFFF8A3D),
        C("Groceries", "Đi chợ", "🛒", 0xFF4CAF50),
        C("Coffee", "Cà phê", "☕", 0xFF8D6E63),
        C("Transport", "Đi lại", "🛵", 0xFF2196F3),
        C("Housing", "Nhà ở", "🏠", 0xFF7E57C2),
        C("Bills", "Điện nước", "💡", 0xFFFFC107),
        C("Phone & internet", "Điện thoại, mạng", "📱", 0xFF00ACC1),
        C("Shopping", "Mua sắm", "🛍️", 0xFFEC407A),
        C("Entertainment", "Giải trí", "🎬", 0xFFAB47BC),
        C("Health", "Sức khỏe", "💊", 0xFFEF5350),
        C("Education", "Học tập", "📚", 0xFF3F51B5),
        C("Kids", "Con cái", "🧸", 0xFFFF7043),
        C("Gifts & events", "Hiếu hỉ", "🎁", 0xFFD81B60),
        C("Other", "Khác", "📦", 0xFF78909C),
    )

    private val income = listOf(
        C("Salary", "Lương", "💼", 0xFF12B886),
        C("Bonus", "Thưởng", "🎉", 0xFF20C997),
        C("Business", "Kinh doanh", "🏪", 0xFF0CA678),
        C("Gifts", "Được cho", "🧧", 0xFFE8590C),
        C("Interest", "Tiền lãi", "🏦", 0xFF1C7ED6),
        C("Other", "Khác", "💰", 0xFF868E96),
    )

    fun wallets(vi: Boolean) = listOf(
        Wallet(name = if (vi) "Tiền mặt" else "Cash", icon = "💵", color = 0xFF12B886, sort = 0),
        Wallet(name = if (vi) "Ngân hàng" else "Bank", icon = "🏦", color = 0xFF1C7ED6, sort = 1),
    )

    fun categories(vi: Boolean): List<Category> =
        expense.mapIndexed { i, c -> Category(name = if (vi) c.vi else c.en, icon = c.icon, color = c.color, type = TxnType.EXPENSE, sort = i) } +
            income.mapIndexed { i, c -> Category(name = if (vi) c.vi else c.en, icon = c.icon, color = c.color, type = TxnType.INCOME, sort = i) }
}
