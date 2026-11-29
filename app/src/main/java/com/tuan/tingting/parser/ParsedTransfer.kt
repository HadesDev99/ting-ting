package com.tuan.tingting.parser

data class ParsedTransfer(
    val bankCode: String,
    val bankName: String,
    val packageName: String,
    val amountVnd: Long,
    val note: String?,
    val rawTitle: String,
    val rawText: String
)
