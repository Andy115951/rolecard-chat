package app.nicecard.tavern.desktop

import app.nicecard.tavern.ModelConnection
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import org.json.JSONObject

internal interface DesktopConnectionStore {
    fun load(): ModelConnection?
    fun save(connection: ModelConnection)
}

private interface SecurityFramework : Library {
    fun SecKeychainCopyDefault(keychain: PointerByReference): Int
    fun SecKeychainFindGenericPassword(
        keychain: Pointer, serviceLength: Int, service: ByteArray, accountLength: Int, account: ByteArray,
        passwordLength: IntByReference?, passwordData: PointerByReference?, item: PointerByReference?,
    ): Int

    fun SecKeychainAddGenericPassword(
        keychain: Pointer, serviceLength: Int, service: ByteArray, accountLength: Int, account: ByteArray,
        passwordLength: Int, password: ByteArray, item: PointerByReference?,
    ): Int

    fun SecKeychainItemModifyAttributesAndData(item: Pointer, attributes: Pointer?, length: Int, data: ByteArray): Int
    fun SecKeychainItemFreeContent(attributes: Pointer?, data: Pointer): Int
}

private interface CoreFoundation : Library {
    fun CFRelease(value: Pointer)
}

internal class MacConnectionStore : DesktopConnectionStore {
    private val security by lazy { Native.load("/System/Library/Frameworks/Security.framework/Security", SecurityFramework::class.java) }
    private val core by lazy { Native.load("/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation", CoreFoundation::class.java) }
    private val service = "app.nicecard.tavern.desktop".encodeToByteArray()
    private val account = "model-connection".encodeToByteArray()

    override fun load(): ModelConnection? = useKeychain { keychain ->
        val length = IntByReference()
        val data = PointerByReference()
        val status = security.SecKeychainFindGenericPassword(
            keychain, service.size, service, account.size, account, length, data, null,
        )
        if (status == ITEM_NOT_FOUND) return@useKeychain null
        check(status == 0)
        val password = requireNotNull(data.value)
        try {
            val profile = JSONObject(password.getByteArray(0, length.value).decodeToString())
            ModelConnection.parse(profile.getString("address"), profile.getString("model"), profile.getString("key"))
        } finally {
            security.SecKeychainItemFreeContent(null, password)
        }
    }

    override fun save(connection: ModelConnection) = useKeychain { keychain ->
        val data = JSONObject().put("address", connection.address.toString())
            .put("model", connection.model).put("key", connection.apiKey).toString().encodeToByteArray()
        val itemRef = PointerByReference()
        try {
            val status = security.SecKeychainFindGenericPassword(
                keychain, service.size, service, account.size, account, null, null, itemRef,
            )
            if (status == ITEM_NOT_FOUND) {
                check(security.SecKeychainAddGenericPassword(
                    keychain, service.size, service, account.size, account, data.size, data, null,
                ) == 0)
            } else {
                check(status == 0)
                val item = requireNotNull(itemRef.value)
                try {
                    check(security.SecKeychainItemModifyAttributesAndData(item, null, data.size, data) == 0)
                } finally {
                    core.CFRelease(item)
                }
            }
        } finally {
            data.fill(0)
        }
    }

    private fun <T> useKeychain(block: (Pointer) -> T): T {
        val reference = PointerByReference()
        check(security.SecKeychainCopyDefault(reference) == 0)
        val keychain = requireNotNull(reference.value)
        return try {
            block(keychain)
        } finally {
            core.CFRelease(keychain)
        }
    }

    private companion object {
        const val ITEM_NOT_FOUND = -25300
    }
}
