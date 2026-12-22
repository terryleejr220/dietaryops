package com.dietaryops.manager.util

object SyscoUpcNormalizer {

    /**
     * Normalizes any scanned barcode string into a standard 12-digit Sysco UPC format.
     * Handles UPC-A, UPC-E, EAN-13, GTIN-14, Code 128, GS1-128, ITF, etc.
     */
    fun normalize(rawInput: String?): String {
        if (rawInput.isNullOrBlank()) return ""

        val trimmedInput = rawInput.trim()

        // If rawInput starts with "(" or "]C1" or contains parenthesized GS1 AIs or FNC1, parse extractedUpc
        if (trimmedInput.contains("(") || trimmedInput.startsWith("]C1") || trimmedInput.contains("\u001D")) {
            val parsed = Gs1BarcodeParser.parseBarcode(trimmedInput)
            if (parsed.extractedUpc.isNotBlank()) {
                return parsed.extractedUpc
            }
        }

        val clean = trimmedInput
            .removePrefix("(01)")
            .removePrefix("01")

        // Strip any non-digit characters for barcode normalization
        val digits = clean.replace(Regex("[^0-9]"), "")
        if (digits.isEmpty()) return clean

        return when {
            // GTIN-14 / ITF-14 with 2 leading zeros ("00") -> 12-digit UPC
            digits.length == 14 && digits.startsWith("00") -> digits.substring(2)

            // GTIN-14 case code starting with indicator 1 + leading zero UPC ("100...") -> 12-digit UPC
            digits.length == 14 && digits.startsWith("100") -> digits.substring(2)

            // EAN-13 with 1 leading zero ("0...") -> 12-digit UPC
            digits.length == 13 && digits.startsWith("0") -> digits.substring(1)

            // Standard 13-digit EAN-13 (without leading zero) -> preserve full 13 digits
            digits.length == 13 -> digits

            // Standard 14-digit GTIN-14 -> preserve full 14 digits
            digits.length == 14 -> digits

            // Standard 12-digit UPC-A
            digits.length == 12 -> digits

            // 11 digits (missing leading zero) -> pad start to 12 digits
            digits.length == 11 -> "0$digits"

            // 10 digits -> pad start to 12 digits
            digits.length == 10 -> "00$digits"

            // 7 digits -> Sysco SUPC (7-digit item number)
            digits.length == 7 -> digits

            // 6 digits -> Sysco SUPC (6-digit item number)
            digits.length == 6 -> digits

            // 5 digits -> Piazza item code (5-digit item number)
            digits.length == 5 -> digits

            // Long or custom barcode -> preserve full digits without truncation
            else -> digits
        }
    }
}
