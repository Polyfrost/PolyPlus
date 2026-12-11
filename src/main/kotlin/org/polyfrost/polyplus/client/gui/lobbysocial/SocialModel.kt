package org.polyfrost.polyplus.client.gui.lobbysocial

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.polyfrost.polyplus.client.gui.DeleteRequest
import org.polyfrost.polyplus.client.gui.ReportRequest
import org.polyfrost.polyplus.client.network.http.responses.Activity
import org.polyfrost.polyplus.client.network.http.responses.PartyInvite
import org.polyfrost.polyplus.client.network.http.responses.PlayerStatus
import org.polyfrost.polyplus.client.party.PartyRepository
import java.util.UUID
import org.polyfrost.polyplus.client.social.PlayerNamesRepository

internal data class SocialPerson(
    val id: String,
    val name: String,
    val seed: UUID,
    val realSkin: Boolean,
    val online: Boolean,
    val activity: String? = null,
    val worldInvited: Boolean = false,
    val since: String? = null,
    val presenceKnown: Boolean = true,
    val pendingInvite: Boolean = false,
    val presence: PlayerStatus = PlayerStatus.Unknown,
    val bestFriend: Boolean = false,
    val popupsMuted: Boolean = false,
    val customStatus: String? = null,
    val nowPlaying: Activity? = null,
    val lastSeenAt: String? = null,
) {
    val lastSeen: String?
        get() = lastSeenAt?.takeUnless { online }?.let(::timeAgo)?.takeIf { it.isNotEmpty() }

    val status: String
        get() = activity?.takeUnless { nowPlaying?.kind == "menu" && (presence == PlayerStatus.Away || presence == PlayerStatus.Busy) } ?: when {
            !online -> lastSeen?.let { "Last seen $it" } ?: "Offline"
            presence == PlayerStatus.Busy -> "Busy"
            presence == PlayerStatus.Away -> "Away"
            presence == PlayerStatus.Mobile -> "On mobile"
            else -> "Online"
        }

    val headline: String
        get() = customStatus?.takeIf { online } ?: status
}

internal data class SocialRequest(val id: Int, val person: SocialPerson, val incoming: Boolean)

internal data class SocialThread(
    val id: Int,
    val title: String,
    val people: List<SocialPerson>,
    val group: Boolean,
    val preview: String?,
    val time: String?,
    val unread: Boolean,
    val unreadCount: Int = 0,
    val special: Boolean,
    val responded: Boolean,
    val clock: String? = null,
    val brief: String? = preview,
    val party: Boolean = false,
    val muted: Boolean = false,
)

internal data class SocialWorld(val id: Int, val host: SocialPerson, val name: String?, val accepted: Boolean, val build: String? = null)

internal data class SocialPartyInvite(val invite: PartyInvite, val host: SocialPerson)

internal enum class SocialList { Friends, Incoming, Outgoing, Blocked, Threads }

internal data class SocialPaging(val more: Set<SocialList> = emptySet(), val loading: Set<SocialList> = emptySet())

internal data class SocialSnapshot(
    val friends: List<SocialPerson>,
    val requests: List<SocialRequest>,
    val blocked: List<SocialPerson>,
    val threads: List<SocialThread>,
    val worlds: List<SocialWorld>,
    val hosting: String?,
    val actAs: String?,
    val delegations: List<SocialPerson>,
    val specialTarget: Boolean,
    val scanningReplies: Boolean,
    val partyInvites: List<SocialPartyInvite> = emptyList(),
    val hiddenThreads: List<SocialThread> = emptyList(),
    val paging: SocialPaging = SocialPaging(),
) {
    val allThreads: List<SocialThread>
        get() = threads + hiddenThreads

    fun loaded(list: SocialList): Int = when (list) {
        SocialList.Friends -> friends.size
        SocialList.Incoming -> requests.count { it.incoming }
        SocialList.Outgoing -> requests.count { !it.incoming }
        SocialList.Blocked -> blocked.size
        SocialList.Threads -> threads.size + hiddenThreads.size
    }

    fun countLabel(count: Int, vararg lists: SocialList): String =
        if (lists.any { it in paging.more }) "$count+" else count.toString()

    val waiting: Int
        get() = requests.count { it.incoming } + worlds.count { !it.accepted } + partyInvites.size

    fun find(id: String?): SocialPerson? = friends.firstOrNull { it.id == id }

    fun personFor(id: String): SocialPerson =
        find(id)
            ?: friends.firstOrNull { PartyRepository.samePlayer(it.id, id) }
            ?: blocked.firstOrNull { PartyRepository.samePlayer(it.id, id) }
            ?: requestWith(id)?.person
            ?: SocialPerson(id, PlayerNamesRepository.nameOr(id), seedOf(id), realSkin = true, online = false, presenceKnown = false)

    fun isFriend(id: String): Boolean = friends.any { PartyRepository.samePlayer(it.id, id) }

    fun isBlocked(id: String): Boolean = blocked.any { PartyRepository.samePlayer(it.id, id) }

    fun requestWith(id: String): SocialRequest? = requests.firstOrNull { PartyRepository.samePlayer(it.person.id, id) }
}

internal sealed interface SocialDetail {
    class Conversation(val chat: ChatConversation, val thread: SocialThread) : SocialDetail

    class Friend(val person: SocialPerson) : SocialDetail
}

internal sealed interface SocialDialog {
    object AddFriend : SocialDialog

    object NewGroup : SocialDialog

    class InviteToGroup(val groupId: Int) : SocialDialog

    class Report(val request: ReportRequest) : SocialDialog

    object MessagesKept : SocialDialog

    class DeleteMessage(val request: DeleteRequest) : SocialDialog

    class Block(val name: String, val friend: Boolean, val onBlock: () -> Unit) : SocialDialog

    class Unblock(val name: String, val onUnblock: () -> Unit) : SocialDialog

    class Notice(val title: String, val text: String) : SocialDialog

    object Settings : SocialDialog

    object EditProfile : SocialDialog

    object SwitchAccount : SocialDialog
}

internal interface SocialSource {
    @Composable
    fun snapshot(): SocialSnapshot

    @Composable
    fun Dialog(dialog: SocialDialog, onDismiss: () -> Unit)

    fun refresh()

    fun loadMore(list: SocialList)

    fun accept(request: SocialRequest)

    fun dismiss(request: SocialRequest)

    fun open(thread: SocialThread)

    fun message(person: SocialPerson)

    fun join(world: SocialWorld)

    fun decline(world: SocialWorld)

    fun inviteToWorld(person: SocialPerson)

    fun remove(person: SocialPerson)

    fun addFriend(person: SocialPerson)

    fun hide(thread: SocialThread)

    fun block(person: SocialPerson)

    fun unblock(person: SocialPerson)

    fun openDirect(player: String)

    fun chatAs(owner: String?)

    fun scanReplies()
}

internal enum class SocialSection { Friends, Party, Discover, Help, Settings, EditProfile }

internal class SocialPageState(val source: SocialSource) {
    var selected by mutableStateOf<String?>(null)
    var dialog: SocialDialog?
        get() = openDialog
        set(value) {
            open(value)
        }
    var section: SocialSection
        get() = openSection
        set(value) {
            openSection = value
        }
    var asideOpen by mutableStateOf(true)
    var friendFilter by mutableStateOf(FriendFilter.All)
    var query by mutableStateOf("")
    var showFriends by mutableStateOf<FriendFilter?>(null)
    var arrivals by mutableStateOf<List<String>>(emptyList())

    fun arrived(player: String): Boolean = arrivals.any { PartyRepository.samePlayer(it, player) }

    fun showProfile(player: String) {
        selected = player
    }

    fun showSection(next: SocialSection) {
        SocialChatLink.close()
        selected = null
        section = next
    }

    fun toggle(person: SocialPerson) {
        selected = person.id.takeUnless { it == selected }
    }

    fun matches(person: SocialPerson): Boolean = query.isBlank() || person.name.contains(query.trim(), ignoreCase = true)

    fun conversation(snapshot: SocialSnapshot): SocialDetail.Conversation? {
        val chat = SocialChatLink.active ?: return null
        val thread = snapshot.allThreads.firstOrNull { it.id == chat.id } ?: return null
        return SocialDetail.Conversation(chat, thread)
    }

    fun friend(snapshot: SocialSnapshot): SocialDetail.Friend? = selected?.let { id -> SocialDetail.Friend(snapshot.personFor(id)) }

    fun detail(snapshot: SocialSnapshot): SocialDetail? = friend(snapshot) ?: conversation(snapshot)

    companion object {
        private var openDialog by mutableStateOf<SocialDialog?>(null)
        private var openSection by mutableStateOf(SocialSection.Friends)

        val dialogOpen: Boolean
            get() = openDialog != null

        fun closeDialog() {
            openDialog = null
        }

        fun open(dialog: SocialDialog?) {
            val page = when (dialog) {
                SocialDialog.Settings -> SocialSection.Settings
                SocialDialog.EditProfile -> SocialSection.EditProfile
                else -> null
            }
            if (page == null) {
                openDialog = dialog
                return
            }
            SocialChatLink.close()
            openSection = page
        }
    }
}
