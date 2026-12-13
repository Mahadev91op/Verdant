package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Single centralized Customer Support configuration for Verdant.
 *
 * SECURITY & POLICY RULES:
 * - WhatsApp uses official HTTPS wa.me chat redirect ONLY — NEVER tel: phone call links.
 * - Email uses standard mailto: intent with pre-filled subject and diagnostic version info.
 * - Update only the constants below to change authorized support channels app-wide.
 */
object SupportConfig {
    /**
     * Authorized international WhatsApp Business / Support number (digits only, country code + number, no '+' or spaces).
     * Configure your authorized DevSamp / Verdant support number here before store release.
     */
    const val WHATSAPP_SUPPORT_NUMBER_INTL: String = "919999999999"

    /**
     * Authorized support email address for Verdant / DevSamp.
     */
    const val SUPPORT_EMAIL: String = "support@devsamp.com"

    const val DEFAULT_WHATSAPP_MESSAGE: String =
        "Hello Verdant Support, I need assistance with my Verdant app."

    const val DEFAULT_EMAIL_SUBJECT: String = "Verdant Support Request"

    /**
     * Builds an official HTTPS wa.me WhatsApp chat URI. Never uses tel: scheme.
     */
    fun buildWhatsAppChatUri(message: String, appVersion: String = ""): Uri {
        val cleanNumber = WHATSAPP_SUPPORT_NUMBER_INTL.filter { it.isDigit() }
        val composed = buildString {
            append(message.trim().ifBlank { DEFAULT_WHATSAPP_MESSAGE })
            if (appVersion.isNotBlank()) {
                append("\n\n[Verdant v$appVersion]")
            }
        }
        return Uri.Builder()
            .scheme("https")
            .authority("wa.me")
            .appendPath(cleanNumber)
            .appendQueryParameter("text", composed)
            .build()
    }

    fun buildWhatsAppUrlString(message: String, appVersion: String = ""): String {
        val cleanNumber = WHATSAPP_SUPPORT_NUMBER_INTL.filter { it.isDigit() }
        val composed = buildString {
            append(message.trim().ifBlank { DEFAULT_WHATSAPP_MESSAGE })
            if (appVersion.isNotBlank()) {
                append(" [Verdant v$appVersion]")
            }
        }
        val encoded = java.net.URLEncoder.encode(composed, "UTF-8").replace("+", "%20")
        return "https://wa.me/$cleanNumber?text=$encoded"
    }

    fun buildSupportEmailUri(subject: String, body: String): Uri {
        val encodedSubject = Uri.encode(subject.trim().ifBlank { DEFAULT_EMAIL_SUBJECT })
        val encodedBody = Uri.encode(body.trim())
        return Uri.parse("mailto:$SUPPORT_EMAIL?subject=$encodedSubject&body=$encodedBody")
    }

    fun openWhatsAppSupport(context: Context, message: String, appVersion: String): Boolean {
        val url = buildWhatsAppUrlString(message, appVersion)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openEmailSupport(context: Context, subject: String, body: String): Boolean {
        val intent = Intent(Intent.ACTION_SENDTO, buildSupportEmailUri(subject, body)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
