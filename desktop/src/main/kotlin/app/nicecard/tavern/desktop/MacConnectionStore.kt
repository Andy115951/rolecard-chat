package app.nicecard.tavern.desktop

import app.nicecard.tavern.ConnectionId
import app.nicecard.tavern.ConnectionProfiles
import app.nicecard.tavern.ModelConnection
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference

internal const val DESKTOP_KEYCHAIN_SERVICE = "app.nicecard.tavern.desktop"

internal interface DesktopConnectionStore {
    fun load(): ConnectionProfiles
    fun save(connection: ModelConnection, makeDefault: Boolean = true): ConnectionProfiles
    fun addCatalogModels(address: String, apiKey: String, modelIds: List<String>, streamReplies: Boolean): ConnectionProfiles
    fun selectDefault(id: ConnectionId): ConnectionProfiles
    fun remove(id: ConnectionId): ConnectionProfiles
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

internal class MacConnectionStore(keychainService: String = DESKTOP_KEYCHAIN_SERVICE) : DesktopConnectionStore {
    private val item = MacKeychainItem("model-connection", keychainService)

    @Synchronized
    override fun load(): ConnectionProfiles {
        val data = item.read() ?: return ConnectionProfiles()
        return try {
            ConnectionProfiles.decode(data)
        } finally {
            data.fill(0)
        }
    }

    override fun save(connection: ModelConnection, makeDefault: Boolean): ConnectionProfiles = update { it.save(connection, makeDefault) }

    override fun addCatalogModels(
        address: String,
        apiKey: String,
        modelIds: List<String>,
        streamReplies: Boolean,
    ): ConnectionProfiles = update { it.addCatalogModels(address, apiKey, modelIds, streamReplies) }

    override fun selectDefault(id: ConnectionId): ConnectionProfiles = update { it.select(id) }

    override fun remove(id: ConnectionId): ConnectionProfiles = update { it.remove(id) }

    @Synchronized
    private fun update(change: (ConnectionProfiles) -> ConnectionProfiles): ConnectionProfiles {
        val current = load()
        val updated = change(current)
        if (updated === current) return current
        val data = updated.encode()
        try {
            item.write(data)
        } finally {
            data.fill(0)
        }
        return updated
    }
}

internal class MacKeychainItem(account: String, keychainService: String = DESKTOP_KEYCHAIN_SERVICE) {
    private val security by lazy { Native.load("/System/Library/Frameworks/Security.framework/Security", SecurityFramework::class.java) }
    private val core by lazy { Native.load("/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation", CoreFoundation::class.java) }
    private val service = keychainService.encodeToByteArray()
    private val account = account.encodeToByteArray()

    fun read(): ByteArray? = useKeychain(::read)

    fun getOrCreate(create: (() -> ByteArray)?): ByteArray = useKeychain { keychain ->
        read(keychain)?.let { return@useKeychain it }
        val data = requireNotNull(create).invoke()
        try {
            val status = add(keychain, data)
            if (status == 0) return@useKeychain data
            check(status == DUPLICATE_ITEM)
            data.fill(0)
            requireNotNull(read(keychain))
        } catch (failure: Exception) {
            data.fill(0)
            throw failure
        }
    }

    fun write(data: ByteArray) = useKeychain { keychain ->
        val itemRef = PointerByReference()
        val status = security.SecKeychainFindGenericPassword(
            keychain, service.size, service, account.size, account, null, null, itemRef,
        )
        if (status == ITEM_NOT_FOUND) {
            check(add(keychain, data) == 0)
        } else {
            check(status == 0)
            val item = requireNotNull(itemRef.value)
            try {
                check(security.SecKeychainItemModifyAttributesAndData(item, null, data.size, data) == 0)
            } finally {
                core.CFRelease(item)
            }
        }
    }

    private fun read(keychain: Pointer): ByteArray? {
        val length = IntByReference()
        val data = PointerByReference()
        val status = security.SecKeychainFindGenericPassword(
            keychain, service.size, service, account.size, account, length, data, null,
        )
        if (status == ITEM_NOT_FOUND) return null
        check(status == 0)
        val password = requireNotNull(data.value)
        return try {
            password.getByteArray(0, length.value)
        } finally {
            security.SecKeychainItemFreeContent(null, password)
        }
    }

    private fun add(keychain: Pointer, data: ByteArray): Int = security.SecKeychainAddGenericPassword(
        keychain, service.size, service, account.size, account, data.size, data, null,
    )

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
        const val DUPLICATE_ITEM = -25299
    }
}
