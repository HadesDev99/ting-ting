package com.tuan.tingting.parser

enum class BankCategory(val label: String) {
    BANK("Ngân hàng"),
    EWALLET("Ví điện tử"),
    SMS("Tin nhắn SMS")
}

data class BankProfile(
    val code: String,
    val displayName: String,
    val packageNames: List<String>,
    val category: BankCategory,
    val enabledByDefault: Boolean = false
) {
    val primaryPackage: String
        get() = packageNames.first()
}

object KnownBanks {
    val all: List<BankProfile> = listOf(
        BankProfile(
            code = "VCB",
            displayName = "Vietcombank",
            packageNames = listOf("com.VCB"),
            category = BankCategory.BANK
        ),
        BankProfile(
            code = "MB",
            displayName = "MB Bank",
            packageNames = listOf("com.mbmobile"),
            category = BankCategory.BANK
        ),
        BankProfile(
            code = "TCB",
            displayName = "Techcombank",
            packageNames = listOf("vn.com.techcombank.bb.app"),
            category = BankCategory.BANK
        ),
        BankProfile(
            code = "BIDV",
            displayName = "BIDV SmartBanking",
            packageNames = listOf("com.vnpay.bidv"),
            category = BankCategory.BANK
        ),
        BankProfile(
            code = "VTB",
            displayName = "VietinBank iPay",
            packageNames = listOf("com.vietinbank.ipay"),
            category = BankCategory.BANK
        ),
        BankProfile(
            code = "ACB",
            displayName = "ACB ONE",
            packageNames = listOf("mobile.acb.com.vn"),
            category = BankCategory.BANK
        ),
        BankProfile(
            code = "TPB",
            displayName = "TPBank",
            packageNames = listOf("com.tpb.mb.gprsandroid"),
            category = BankCategory.BANK
        ),
        BankProfile(
            code = "VPB",
            displayName = "VPBank NEO",
            packageNames = listOf("com.vnpay.vpbankonline"),
            category = BankCategory.BANK
        ),
        BankProfile(
            code = "STB",
            displayName = "Sacombank Pay",
            packageNames = listOf("com.sacombank.ewallet", "mb.sacombank"),
            category = BankCategory.BANK
        ),
        BankProfile(
            code = "AGR",
            displayName = "Agribank Plus",
            packageNames = listOf("com.vnpay.Agribank3g"),
            category = BankCategory.BANK
        ),
        BankProfile(
            code = "VIB",
            displayName = "MyVIB",
            packageNames = listOf("com.vib.myvib2"),
            category = BankCategory.BANK
        ),
        BankProfile(
            code = "SHB",
            displayName = "SHB Mobile",
            packageNames = listOf("vn.shb.mbanking"),
            category = BankCategory.BANK
        ),
        BankProfile(
            code = "OCB",
            displayName = "OCB OMNI",
            packageNames = listOf("vn.com.ocb.omni4"),
            category = BankCategory.BANK
        ),
        BankProfile(
            code = "CAKE",
            displayName = "Cake by VPBank",
            packageNames = listOf("xyz.be.cake"),
            category = BankCategory.BANK
        ),
        BankProfile(
            code = "TIMO",
            displayName = "Timo Digital Bank",
            packageNames = listOf("io.lifestyle.plus"),
            category = BankCategory.BANK
        ),
        BankProfile(
            code = "MOMO",
            displayName = "MoMo",
            packageNames = listOf("com.mservice.momotransfer"),
            category = BankCategory.EWALLET
        ),
        BankProfile(
            code = "ZALOPAY",
            displayName = "ZaloPay",
            packageNames = listOf("vn.com.vng.zalopay"),
            category = BankCategory.EWALLET
        ),
        BankProfile(
            code = "SMS",
            displayName = "Tin nhắn SMS ngân hàng",
            packageNames = listOf(
                "com.google.android.apps.messaging",
                "com.samsung.android.messaging",
                "com.android.mms"
            ),
            category = BankCategory.SMS
        )
    )

    private val byPackage: Map<String, BankProfile> = buildMap {
        for (profile in all) {
            for (pkg in profile.packageNames) {
                put(pkg, profile)
            }
        }
    }

    fun findByPackage(packageName: String): BankProfile? = byPackage[packageName]

    fun defaultEnabledPackages(): Set<String> = all
        .filter { it.enabledByDefault }
        .flatMap { it.packageNames }
        .toSet()
}
