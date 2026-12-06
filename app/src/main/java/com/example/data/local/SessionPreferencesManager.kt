package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.BatteryOptimizationMode
import com.example.data.model.FamilyGroup
import com.example.data.model.HistoryRetentionPeriod
import java.security.SecureRandom
import java.util.UUID

data class UserSessionProfile(
    val userId: String,
    val name: String,
    val email: String?,
    val relationship: String,
    val role: String,
    val isAdmin: Boolean
)

/**
 * Gerenciador persistente de identidade por dispositivo/usuário e sessão do grupo familiar.
 * Garante que cada instalação possua seu próprio ID único (eliminando colisão de "mem_user"
 * entre múltiplos celulares reais no Cloud Firestore) e preserva o grupo familiar e preferências
 * entre reinicializações do aplicativo e serviços em segundo plano.
 */
object SessionPreferencesManager {

    private const val PREFS_NAME = "familia_segura_session_prefs"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_FIREBASE_UID = "firebase_uid"
    private const val KEY_FCM_TOKEN = "fcm_token"
    private const val KEY_GROUP_ID = "group_id"
    private const val KEY_GROUP_CODE = "group_invite_code"
    private const val KEY_GROUP_NAME = "group_name"
    private const val KEY_USER_NAME = "user_name"
    private const val KEY_USER_EMAIL = "user_email"
    private const val KEY_USER_RELATIONSHIP = "user_relationship"
    private const val KEY_USER_ROLE = "user_role"
    private const val KEY_IS_ADMIN = "is_admin"
    private const val KEY_HISTORY_RETENTION = "history_retention"
    private const val KEY_BATTERY_MODE = "battery_mode"
    private const val KEY_DISCREET_SOS = "discreet_sos_enabled"

    private const val INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val secureRandom = SecureRandom()

    private fun prefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun generateUserId(): String {
        val raw = UUID.randomUUID().toString().replace("-", "").lowercase()
        return "usr_${raw.take(12)}"
    }

    fun generateInviteCode(): String {
        val suffix = buildString(6) {
            repeat(6) {
                append(INVITE_ALPHABET[secureRandom.nextInt(INVITE_ALPHABET.length)])
            }
        }
        return "FAM-$suffix"
    }

    @Synchronized
    fun getUserId(context: Context): String {
        val sp = prefs(context)
        val existing = sp.getString(KEY_USER_ID, null)
        if (!existing.isNullOrBlank() && existing != "mem_user") {
            return existing
        }
        val generated = generateUserId()
        sp.edit().putString(KEY_USER_ID, generated).apply()
        return generated
    }

    fun getFirebaseUid(context: Context): String? {
        return prefs(context).getString(KEY_FIREBASE_UID, null)?.takeIf { it.isNotBlank() }
    }

    fun setFirebaseUid(context: Context, uid: String) {
        prefs(context).edit().putString(KEY_FIREBASE_UID, uid).apply()
    }

    fun getFcmToken(context: Context): String? {
        return prefs(context).getString(KEY_FCM_TOKEN, null)?.takeIf { it.isNotBlank() }
    }

    fun setFcmToken(context: Context, token: String) {
        prefs(context).edit().putString(KEY_FCM_TOKEN, token).apply()
    }

    @Synchronized
    fun getGroupCode(context: Context): String {
        val sp = prefs(context)
        val existing = sp.getString(KEY_GROUP_CODE, null)
        if (!existing.isNullOrBlank()) {
            return existing
        }
        val generatedCode = generateInviteCode()
        sp.edit()
            .putString(KEY_GROUP_CODE, generatedCode)
            .putString(KEY_GROUP_ID, "group_${generatedCode.lowercase()}")
            .apply()
        return generatedCode
    }

    fun getGroupName(context: Context): String {
        return prefs(context).getString(KEY_GROUP_NAME, null)?.takeIf { it.isNotBlank() }
            ?: "Minha Família"
    }

    fun getFamilyGroup(context: Context): FamilyGroup {
        val userId = getUserId(context)
        val code = getGroupCode(context)
        val name = getGroupName(context)
        val groupId = prefs(context).getString(KEY_GROUP_ID, null)?.takeIf { it.isNotBlank() }
            ?: "group_${code.lowercase()}"
        return FamilyGroup(
            id = groupId,
            name = name,
            inviteCode = code,
            adminMemberId = userId
        )
    }

    fun saveFamilyGroup(context: Context, inviteCode: String, groupName: String, adminMemberId: String? = null) {
        val cleanCode = inviteCode.trim().uppercase()
        val editor = prefs(context).edit()
            .putString(KEY_GROUP_CODE, cleanCode)
            .putString(KEY_GROUP_ID, "group_${cleanCode.lowercase()}")
            .putString(KEY_GROUP_NAME, groupName.trim().ifBlank { "Família $cleanCode" })
        if (!adminMemberId.isNullOrBlank()) {
            // Mantém referência se necessário
        }
        editor.apply()
    }

    fun getUserProfile(context: Context): UserSessionProfile {
        val sp = prefs(context)
        val userId = getUserId(context)
        return UserSessionProfile(
            userId = userId,
            name = sp.getString(KEY_USER_NAME, null)?.takeIf { it.isNotBlank() } ?: "Você",
            email = sp.getString(KEY_USER_EMAIL, null)?.takeIf { it.isNotBlank() },
            relationship = sp.getString(KEY_USER_RELATIONSHIP, null)?.takeIf { it.isNotBlank() } ?: "Administrador",
            role = sp.getString(KEY_USER_ROLE, null)?.takeIf { it.isNotBlank() } ?: "Administrador",
            isAdmin = sp.getBoolean(KEY_IS_ADMIN, true)
        )
    }

    fun saveUserProfile(
        context: Context,
        name: String,
        email: String? = null,
        relationship: String,
        role: String,
        isAdmin: Boolean
    ) {
        prefs(context).edit()
            .putString(KEY_USER_NAME, name.trim().ifBlank { "Você" })
            .putString(KEY_USER_EMAIL, email?.trim() ?: "")
            .putString(KEY_USER_RELATIONSHIP, relationship.trim().ifBlank { "Membro" })
            .putString(KEY_USER_ROLE, role.trim().ifBlank { "Membro" })
            .putBoolean(KEY_IS_ADMIN, isAdmin)
            .apply()
    }

    fun getHistoryRetention(context: Context): HistoryRetentionPeriod {
        val raw = prefs(context).getString(KEY_HISTORY_RETENTION, null) ?: return HistoryRetentionPeriod.HOURS_24
        return runCatching { HistoryRetentionPeriod.valueOf(raw) }.getOrDefault(HistoryRetentionPeriod.HOURS_24)
    }

    fun setHistoryRetention(context: Context, period: HistoryRetentionPeriod) {
        prefs(context).edit().putString(KEY_HISTORY_RETENTION, period.name).apply()
    }

    fun getBatteryMode(context: Context): BatteryOptimizationMode {
        val raw = prefs(context).getString(KEY_BATTERY_MODE, null) ?: return BatteryOptimizationMode.BALANCED
        return runCatching { BatteryOptimizationMode.valueOf(raw) }.getOrDefault(BatteryOptimizationMode.BALANCED)
    }

    fun setBatteryMode(context: Context, mode: BatteryOptimizationMode) {
        prefs(context).edit().putString(KEY_BATTERY_MODE, mode.name).apply()
    }

    fun isDiscreetSosEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_DISCREET_SOS, true)
    }

    fun setDiscreetSosEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_DISCREET_SOS, enabled).apply()
    }
}
