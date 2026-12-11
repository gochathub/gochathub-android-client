package com.cometchat.uikit.core.hub

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.IOException
import java.security.GeneralSecurityException

/** Session state surface; [HubStore] is the encrypted implementation. */
public interface HubSession {
    public var token: String
    public var deviceId: String
    public var baseUrl: String
    public fun hasSession(): Boolean
    public fun wipe()
}

/**
 * Token + device state, encrypted at rest. One instance per process, created
 * by [Hub]. Token rides `Authorization: Bearer` on REST and the WS upgrade.
 */
public class HubStore(private val context: Context) : HubSession {
    // A restored backup or device transfer brings the file but not its Keystore key.
    private val prefs: SharedPreferences = openOrReset(
        open = {
            EncryptedSharedPreferences.create(
                context,
                PREFS_NAME,
                MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        },
        reset = { context.deleteSharedPreferences(PREFS_NAME) }
    )

    override public var deviceId: String
        get() = prefs.getString(KEY_DEVICE_ID, null).orEmpty()
        set(value) = prefs.edit().putString(KEY_DEVICE_ID, value).apply()

    override var token: String
        get() = prefs.getString(KEY_TOKEN, null).orEmpty()
        set(value) = prefs.edit().putString(KEY_TOKEN, value).apply()

    /** Server base URL; last used login wins. */
    override var baseUrl: String
        get() = prefs.getString(KEY_BASE_URL, null).orEmpty()
        set(value) = prefs.edit().putString(KEY_BASE_URL, value).apply()

    override fun wipe() {
        deviceId = ""
        token = ""
    }

    override fun hasSession(): Boolean = token.isNotEmpty()

    private companion object {
        const val PREFS_NAME = "gochathub_secure"
        const val KEY_TOKEN = "token"
        const val KEY_DEVICE_ID = "device_id"
        const val KEY_BASE_URL = "base_url"
    }
}

internal fun <T> openOrReset(open: () -> T, reset: () -> Unit): T = try {
    open()
} catch (e: GeneralSecurityException) {
    reset()
    open()
} catch (e: IOException) {
    reset()
    open()
}