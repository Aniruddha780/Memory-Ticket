package com.example.ui.scanner

import android.content.Context
import com.example.model.TicketDraft
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import java.util.Locale

object TicketCodeScanner {

    fun scan(
        context: Context,
        onCodeScanned: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        runCatching {
            val options = GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                    Barcode.FORMAT_CODE_128,
                    Barcode.FORMAT_QR_CODE,
                    Barcode.FORMAT_CODE_39
                )
                .enableAutoZoom()
                .build()
            val scanner = GmsBarcodeScanning.getClient(context, options)
            scanner.startScan()
                .addOnSuccessListener { barcode ->
                    val raw = barcode.rawValue?.trim().orEmpty()
                    if (raw.isNotEmpty()) {
                        onCodeScanned(raw)
                    } else {
                        onError("Empty Code | No ticket code was detected. Please try scanning again.")
                    }
                }
                .addOnFailureListener { err ->
                    onError("Scanner Unavailable | ${err.localizedMessage ?: "Google Play Services code scanner could not open."}")
                }
        }.onFailure { err ->
            onError("Scanner Unavailable | ${err.localizedMessage ?: "Unable to start code scanner on this device."}")
        }
    }

    fun normalizeScannedCode(rawCode: String): String =
        rawCode.trim().uppercase(Locale.US).filter { it in 'A'..'Z' || it in '0'..'9' }

    fun findTicketByScannedCode(tickets: List<TicketDraft>, rawCode: String): TicketDraft? {
        val rawUpper = rawCode.trim().uppercase(Locale.US)
        val cleaned = normalizeScannedCode(rawCode)
        if (cleaned.isEmpty()) return null
        val digitsOnly = cleaned.filter { it.isDigit() }
        return tickets.firstOrNull { ticket ->
            ticket.uniqueCode.uppercase(Locale.US) == cleaned
        } ?: tickets.firstOrNull { ticket ->
            ticket.serialNumber.trim().uppercase(Locale.US) == rawUpper ||
                normalizeScannedCode(ticket.serialNumber) == cleaned
        } ?: if (cleaned.length < 12 && digitsOnly.length >= 4) {
            tickets.firstOrNull { ticket ->
                ticket.serialNumber.filter { it.isDigit() }.endsWith(digitsOnly)
            }
        } else {
            null
        }
    }
}
