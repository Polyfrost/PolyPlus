package org.polyfrost.polyplus.client.launcher

import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.PolyPlusClient
import java.time.Duration
import java.time.Instant
import java.util.UUID

object OneLauncherAccounts {
    private val LOGGER = LogManager.getLogger("PolyPlus/Accounts")

    data class Account(
        val id: UUID,
        val username: String,
        val microsoft: Boolean,
        val refreshable: Boolean,
        val active: Boolean,
        val expired: Boolean,
    )

    fun list(): List<Account> {
        SessionAccounts.capture()
        val store = LauncherAccountStore.load()
        val session = SessionAccounts.transientAccount(store)
        val activeId = SessionAccounts.activeId?.let { LauncherAccountStore.parseUuid(it) }
            ?: store.defaultUser?.let { LauncherAccountStore.parseUuid(it) }
            ?: store.users.keys.firstNotNullOfOrNull { LauncherAccountStore.parseUuid(it) }

        // Store order is add order (newest last); the unsaved launch account predates all of them
        return (listOfNotNull(session) + store.users.values).mapNotNull { stored ->
            val id = LauncherAccountStore.parseUuid(stored.id) ?: return@mapNotNull null
            val microsoft = LauncherAccountStore.isMicrosoft(stored)
            Account(
                id = id,
                username = stored.username,
                microsoft = microsoft,
                refreshable = LauncherAccountStore.isRefreshable(stored),
                active = id == activeId,
                // The launch account has no refresh token so it can never be refreshed
                expired = microsoft && stored !== session && LauncherAccountStore.isExpired(stored.expires),
            )
        }
    }

    fun switchTo(id: UUID): Boolean {
        SessionAccounts.capture()
        val store = LauncherAccountStore.load()
        val stored = store.users[id.toString()]
            ?: store.users.values.firstOrNull { LauncherAccountStore.parseUuid(it.id) == id }
            ?: SessionAccounts.find(id)?.let { session ->
                if (!AccountSwitch.apply(session)) return false
                SessionAccounts.markActive(session.id)
                PolyPlusClient.refresh()
                return true
            }
            ?: run {
                LOGGER.warn("Cannot switch: account {} not in store", id)
                return false
            }
        if (!AccountSwitch.apply(stored)) return false
        SessionAccounts.markActive(stored.id)
        LauncherAccountStore.save(store.copy(defaultUser = stored.id))
        SessionRefresh.refreshAfterSwitch(stored)
        PolyPlusClient.refresh()
        return true
    }

    fun remove(id: UUID): Boolean {
        // accounts are removed in OneClient itself
        if (OneClient.brokered) return false
        val store = LauncherAccountStore.load()
        val key = store.users.keys.firstOrNull { LauncherAccountStore.parseUuid(it) == id }
            ?: return SessionAccounts.dismiss(id)
        val users = store.users.toMutableMap().apply { remove(key) }
        val default = if (store.defaultUser == key) users.keys.firstOrNull() else store.defaultUser
        LauncherAccountStore.save(store.copy(users = users, defaultUser = default))
        return true
    }

    suspend fun beginLogin(): MicrosoftAuth.MicrosoftLoginSession {
        if (OneClient.brokered) {
            // signing in here would put a real token in the game
            OneClient.addAccount()
            error("Sign in from the OneClient window. The new account shows up here afterwards.")
        }
        return MicrosoftAuth.beginLogin()
    }

    suspend fun finishLogin(session: MicrosoftAuth.MicrosoftLoginSession): Account {
        val account = MicrosoftAuth.finishLogin(session)
        commit(account, makeDefaultIfNone = true)
        return account.toAccount(active = false)
    }

    fun cancelLogin(session: MicrosoftAuth.MicrosoftLoginSession) = MicrosoftAuth.cancelLogin(session)

    suspend fun refresh(id: UUID, refreshClient: Boolean = true): Account {
        if (OneClient.brokered) {
            // OneClient's broker always holds a fresh token
            val current = OneClient.credentials()
            val stored = current.users.values.firstOrNull { LauncherAccountStore.parseUuid(it.id) == id }
                ?: error("That account isn't in OneClient any more")
            return stored.toAccount(active = current.defaultUser == stored.id)
        }
        val store = LauncherAccountStore.load()
        val key = store.users.keys.firstOrNull { LauncherAccountStore.parseUuid(it) == id }
            ?: error("Account not found")
        val stored = store.users[key] ?: error("Account not found")
        require(LauncherAccountStore.isMicrosoft(stored)) {
            "Only Microsoft accounts can be refreshed"
        }

        val refreshed = MicrosoftAuth.refreshAccount(stored)

        val current = LauncherAccountStore.load()
        val users = current.users.toMutableMap().apply { put(key, refreshed) }
        LauncherAccountStore.save(current.copy(users = users))

        val isDefault = SessionAccounts.activeId?.let { LauncherAccountStore.parseUuid(it) == id }
            ?: (current.defaultUser == key)
        if (isDefault) {
            AccountSwitch.apply(refreshed)
            if (refreshClient) PolyPlusClient.refresh()
        }
        return refreshed.toAccount(active = isDefault)
    }

    fun addOffline(rawUsername: String): Account {
        require(!OneClient.brokered) { "Add accounts in OneClient" }
        val username = rawUsername.trim()
        val store = LauncherAccountStore.load()
        val session = SessionAccounts.transientAccount(store)

        require(username.length in 3..16) { "Username must be 3-16 characters" }
        require(username.all { it.isLetterOrDigit() && it.code < 128 || it == '_' }) {
            "Username may only contain letters, digits, and underscores"
        }
        val taken = (store.users.values + listOfNotNull(session)).any {
            !LauncherAccountStore.isMicrosoft(it) && it.username.equals(username, ignoreCase = true)
        }
        require(!taken) { "You already have an offline account named $username" }

        val account = LauncherAccountStore.StoredAccount(
            id = LauncherAccountStore.offlineUuid(username).toString(),
            username = username,
            expires = Instant.now().plus(Duration.ofDays(3650)).toString(),
            kind = "offline",
        )

        commit(account, makeDefaultIfNone = false)
        return account.toAccount(active = false)
    }

    private fun commit(account: LauncherAccountStore.StoredAccount, makeDefaultIfNone: Boolean) {
        val store = LauncherAccountStore.load()
        val users = store.users.toMutableMap().apply { put(account.id, account) }
        val default = if (makeDefaultIfNone && store.defaultUser == null) account.id else store.defaultUser
        LauncherAccountStore.save(store.copy(users = users, defaultUser = default))
    }

    private fun LauncherAccountStore.StoredAccount.toAccount(active: Boolean) = Account(
        id = LauncherAccountStore.parseUuid(id) ?: UUID(0L, 0L),
        username = username,
        microsoft = LauncherAccountStore.isMicrosoft(this),
        refreshable = LauncherAccountStore.isRefreshable(this),
        active = active,
        expired = LauncherAccountStore.isMicrosoft(this) && LauncherAccountStore.isExpired(expires),
    )
}
