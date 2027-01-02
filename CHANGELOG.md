# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [2.8.2] - 2027-01-02

### Added

- Buttons on the V1 main menu that open your replays from Keyframe, Flashback or Replay Mod
- A Party setting to turn off the notification you get when your party leader switches servers or hosts a world

### Changed

- You can now join servers such as mcpvp.club with Hotwire installed. Servers can still use Hotwire's own server-side opt-out

### Fixed

- Your avatar in the main menu showing a broken black and pink skin while Stream Hider shows the default one

## [2.8.1] - 2026-12-31

### Changed

- Less CPU use in the background while you aren't hosting, joining a friend's world or in party voice

### Fixed

- Switching accounts while the old account's session was still being refreshed no longer puts you back on the old account
- Removing an account while its session is being refreshed no longer saves it again
- Removing the account you started the game with takes it out of the account list right away, not only on the second try
- Signing in again to the account you're using, for example after its session expired, also signs the running game in again
- Minecraft's own friends list keeps working after your session was renewed, on Minecraft 26.2 and newer
- Minecraft's own friends list no longer gets live updates for the previous account after switching, on Minecraft 26.4
- The badge next to names is no longer dim with ImmediatelyFast on Minecraft 1.21.1 to 26.1
- Player heads show your new skin right after you change it, including in the Tab player list
- Players no longer disappear behind their own translucent cosmetics and emotes on 1.8.9 with Argentum
- The game no longer gets stuck on "Switching mods. One moment." after Hotwire leaves a world or server

## [2.8.0] - 2026-12-25

### Added

- Support for Better Cloaks. Its capes show in game, in the lobby and in previews, and it has its own section on the Capes page with a button that opens its settings

### Removed

- The OptiFine, MinecraftCapes, Cosmetica and Other cape mods sections on the Capes page, including equipping Cosmetica capes. Install Better Cloaks to pick between outside cape services

### Fixed

- Your Minecraft cape no longer covers capes from other cape mods

## [2.7.13] - 2026-12-25

### Added

- The Marketplace and Wardrobe show featured cosmetics
- Drag or click the media card's progress bar to jump to that part of the song
- New panorama for 26.4

### Changed

- Redeem code in the Marketplace also accepts a friend's referral code
- Add friend shows new players where to enter a friend's referral code, above their own code, with how long they have left to use one
- The Marketplace shows every bundle instead of only the newest one
- Detail Armor Bar's armor durability alerts are now off by default. This also turns them off once for existing players, and you can turn them back on with Durability Alerts in its settings
- The media card leaves extras like "(Official Video)" out of song titles
- Dynamic FOV on 1.8.9 moved to Argentum Extras' Camera Effects settings
- PolyPlus requires Fabric Loader 0.19.5 or newer (0.20.1 on 26.4)
- Stopped logging warnings about mods that aren't installed

### Fixed

- Friend limit errors show a readable message instead of raw JSON
- The Add friend dialog says why you can't use a referral code, and tells you when you typed one into the username box
- StreamHider no longer hides the server, your location or chat by default in OneConfig profiles. Profiles where you changed StreamHider's settings stay as they are
- The media card no longer shows a made-up time when the player gives no position or length
- The lobby wave reveal now works properly with Argentum
- EvergreenHUD's media buttons no longer block clicks on the main menu and lobby while the media card is hidden behind them
- Lights in the lobby update properly on 1.8.9 with PolyFullBright 1.1.1 or newer
- Minecraft 1.8.9 no longer reloads all resources after OneConfig downloads its sounds, only the sounds
- Keyframe Integration

## [2.7.12] - 2026-12-22

### Added

- Settings to turn off sponsored servers (Multiplayer) and crash reports (Privacy)
- Apollo borders show on 1.21 and 26.x, like on Lunar Client

### Changed

- Apollo transfers connect right away with no prompt, like on Lunar Client
- The Apollo crystal optimizer only works on 1.21 and 26.x, like on Lunar Client

### Fixed

- Nameplate effects work properly with Cera on 1.8.9
- The Apollo height limit plane is no longer darker from below
- Apollo transfers to an invalid address are turned down instead of disconnecting you
- Creating a OneConfig profile no longer accepts the Terms of Service again after you declined them

## [2.7.11] - 2026-12-22

### Changed

- Apollo features now behave like they do on Lunar Client
- Apollo markers are drawn on the screen with Lunar Client's size, hover, sound and chat message
- Apollo holograms stack from the bottom line up, and team markers are arrows with a distance line for players out of sight
- Apollo cooldowns show times like 9.5s and 1m59s, and cooldowns with no icon are not shown
- Apollo timers show only the time, stop when reset, and show a message and title when they end
- Apollo notifications show their icon and stay up for the time the server sets
- Apollo borders stop you from walking through them, and beams show in every world within render distance
- A hidden arm or helmet also hides the held item or the block worn on the head

### Fixed

- The attack cooldown resets after a missed hit on servers that turn off the miss penalty, so the hit animation looks right on Minemen and PvP Club
- Apollo transfers work on servers that don't accept transfer packets
- Apollo subtitles show when they are sent on their own
- Apollo live chat messages move to the bottom when they update
- The Apollo anti portal traps rule keeps chat open in a nether portal on 1.21.1
- Hitting an end crystal with the crystal optimizer on only removes it when the hit does damage

## [2.7.10] - 2026-12-21

### Added

- Settings to turn each Apollo feature on or off, like waypoints, holograms, team markers and server titles
- Apollo cooldowns, timers and the height limit are HUDs you can move in the HUD editor

### Changed

- StreamHider no longer hides the server, your location or chat by default, including on existing installs
- Apollo holograms, team markers, waypoints and staff X-ray ores are drawn in the world, and stay visible at low render distances
- Apollo titles use the server's scale and fade times
- Apollo transfers work like vanilla transfers and skip the prompt when the target server's DNS allows the server you are on

### Fixed

- Pet and player previews keep the pet and the player's feet above the fade at the bottom
- Apollo features keep working after a proxy moves you to another server
- Apollo coloured fire and entity effects are cleared when players unload or you change worlds
- Apollo mod setting requests are answered, so servers can read the features you have on
- Apollo clocks placed by the server show at the server's position
- The Apollo overlay is drawn under chat

## [2.7.9] - 2026-12-21

### Fixed

- Nametags from Apollo servers show in the world like normal nametags instead of as a second, large tag drawn over the screen
- Hotwire no longer opens by itself over the main menu after a crash

## [2.7.8] - 2026-12-21

### Added

- Support for Lunar Client's Apollo server API, so servers that use it can show waypoints, cooldowns, titles, glow, borders, nametags, holograms, notifications and more
- Support for version 2 of the PolyPlus server API
- Other mods can add their own buttons to the main menu
- Cosmetics unlocked by linking Discord show a "Link Discord to unlock" action in the Store instead of checkout

### Fixed

- The pause screen's media card shows "Spotify" for the Spotify desktop app on Windows instead of leaving the name out
- The pause screen's media card shows the artist and album correctly for the Apple Music app on Windows
- The Pause media setting no longer starts or stops your music by mistake if you pause or resume it yourself while the menu is open
- The pause screen's media card no longer keeps the last song's cover on Windows
- The tab list badge shows before the name again on most servers. The small badge on the player head is now only for servers with custom tab icons or fonts

## [2.7.7] - 2026-12-20

### Changed

- Player heads are drawn in 3D

### Fixed

- The tab list badge no longer widens the name column when heads are shown, so server tab layouts no longer shift. If the badge does not fit before the name, a smaller one sits on the player head
- Turning your player in the wardrobe no longer moves the background when you have a pet equipped
- The Mouse settings page now has the Raw Input toggle on 26.2 and older, like the vanilla settings (1.8.9 needs Pylon)
- Clicking a door on the lobby's advent board opens the calendar on that day
- Unequipping a glove pair in the Marketplace removes both gloves, not just one
- Message notifications show a chat icon instead of the info icon
- Debugify users are no longer kicked by some servers' sign checks
- Expanded scene cards show the full reason a scene can't be used
- Legs no longer show through boots while walking or sneaking

## [2.7.6] - 2026-12-19

### Added

- A "Connection Notifications" option can hide the notifications shown when the connection to PolyPlus drops or comes back

### Fixed

- PolyPlus no longer reconnects and refetches everything every second when its server keeps dropping the connection
- The 26.4 server compatibility layer now works for more servers, such as MCC Island

## [2.7.5] - 2026-12-18

### Added

- Players on Minecraft 26.4.1 can now join 26.4 servers, and the server list no longer shows them as incompatible

### Fixed

- Resizing the window on the vanilla Options screen no longer adds another OneClient button each time
- The main menu lobby stays on screen during background resource reloads, such as after leaving a server with a resource pack

## [2.7.4] - 2026-12-17

### Fixed

- Partner servers at the top of the server list now show in each player's own random order too. Everyone gets a new order once with this update

## [2.7.3] - 2026-12-17

### Changed

- Sponsored servers show in a random order for each player, and the order stays the same between launches

## [2.7.2] - 2026-12-17

### Changed

- LootBeams is off by default. Players who have it on now find it off once, and it stays on if they turn it back on

### Fixed

- A broken panorama cache no longer drops resource packs

## [2.7.1] - 2026-12-16

### Changed

- Sponsored servers can be shown only on the Minecraft versions they support

### Fixed

- Typing in chat no longer re-checks the whole message for emoji every frame
- Onboarding offers mod cards you haven't answered yet after switching Minecraft versions or installing a mod
- The Mount Opacity card shows on 1.8.9
- The Fullbright card in the setup works with BetterGamma, separately on 1.8.9 and modern

## [2.7.0] - 2026-12-15

### Fixed

- The lobby, pause, social and connection screens get smaller at low GUI scales instead of always filling the window

## [2.6.9] - 2026-12-15

### Changed

- Colored auras like Crystal Aura take the aura tint again

### Fixed

- Fullbright mods like BetterGamma and Gamma Utils no longer wash out the lobby
- The lobby wave reveal works with Argentum 1.2
- Advent calendar door numbers no longer flicker on 1.8.9 with mods that force text shadows
- MinecraftCapes capes follow your cape order on 1.8.9
- Switching pages while a reward is showing, like Play → All, closes the reward instead of doing nothing
- Closing Customize returns to the vanilla pause menu when the Unfocused style showed it
- The emoji picker search gets typed characters on 1.21.1 and 1.21.11

## [2.6.8] - 2026-12-12

### Added

- Referral codes: share yours from Social → Add friend or the events page, and new players can enter a friend's code there

### Fixed

- 1.8.9 name tags stay hidden behind water again with PolyNametag
- The lobby keeps mod data with Lithostitched and other mods that add their own data registries
- The lobby no longer turns off with mods like Sophisticated Backpacks when a mod item can't load its components

## [2.6.7] - 2026-12-11

### Changed

- BetterGamma now shows as "Gamma (Fullbright)" in the mod list

## [2.6.6] - 2026-12-11

### Changed

- PolyPlus no longer works with wWaypoints versions older than 0.9.0

### Fixed

- The multiplayer screen no longer crashes while a sponsored server is still loading

## [2.6.5] - 2026-12-11

### Changed

- Sponsored servers show at the top of the server list with a dismiss button. Dismissed ones move to the Sponsored section, where you can restore them

## [2.6.4] - 2026-12-11

### Added

- Sponsored servers in the lobby server list sit in their own section that you can collapse or dismiss

### Changed

- Texture sheet cosmetics and lobby props play at 10 fps
- Animated capes copy frames faster and use less memory
- The launcher terms check no longer reads settings.json on every call
- PolyPlus stops polling and EOS login while Mojang rejects your session

### Fixed

- Wings sit behind capes instead of clipping through them
- No gap shows between the left and right boots
- Colored auras keep their own colors instead of taking the aura tint
- Aura icons in the wardrobe show the right particle
- The lobby is no longer grey with Voxy-aware Iris shader packs
- Lobby screens stay visible with Impact Frames
- The lobby stays open across the F3+F6 debug screen
- Bobby no longer touches the lobby and preview worlds
- Dynamic FPS keeps its frame rate without flipping its state
- The vanilla panorama shows on 26.4
- Small caps in server MOTDs draw as scaled capitals
- Esc dismisses chat emoji suggestions, and they stay dismissed until you leave the word
- The pause menu skips Essential's menu build on the hidden capture screen
- The player preview cape matches the rendered skin
- Unequipping a cosmetic removes it from the marketplace preview
- The server player list tooltip updates once a ping finishes
- Event rewards and cover images reset when the event changes
- Microsoft outages are no longer reported as a revoked sign-in
- The launcher's signed-out flag is kept when accounts are saved
- The saved token expiry is the Minecraft token's, not the Microsoft token's
- Bundled mods missing from the mod order are sorted properly

## [2.6.3] - 2026-12-09

### Added

- Added support for Minecraft 26.4
- A new Cursor on Disconnect option puts the cursor on Disconnect (or Save and Quit) when you pause

### Changed

- Needs OneConfig 1.11.2 and PolyCompose 3.1.5
- The Socials keybind now defaults to Shift + K, since Shift + ` also toggles Discord's overlay. If you never changed it, it moves to Shift + K for you
- The startup timing notice says OneClient when you launch through the OneClient launcher (#596)
- The Pet Play cosmetics option is now called Pet Interactions
- Party presence no longer reads lobby scene files every tick
- The OneConfig mod list shows LootBeams, EffectTimerPlus, and VignetteTweaks as Loot Beams, Effect Timer, and Vignette Tweaks

### Fixed

- Host World no longer shows next to Open to LAN in the pause menu when the Host World button setting is off
- The game no longer crashes on startup with VulkanMod
- The main menu account pill updates after you switch accounts
- Flashback prompts open over the OneClient pause screen
- The Spotlight pause stage gives the camera and HUD back when OneConfig's HUD editor opens
- The party bar keeps the player head square when space is tight
- Temporary server errors while connecting to PolyPlus no longer show raw error text
- Weekdays without play show an empty bar in the Stats week chart
- Cosmetics on 1.8.9 no longer lose faces after a stuck arrow's hitbox renders
- The advent tree and gifts stay in the lobby when the event board doesn't fit
- Lobby collisions for top slabs, signs, banners, pressure plates, and open fence gates are right on 1.8.9
- Saved lobby scenes stay available with extra resource packs enabled

## [2.6.2] - 2026-12-07

### Changed

- Needs PolyCompose 3.1.3

### Removed

- Dropped support for Minecraft 1.21.4–1.21.10

### Fixed

- Cape glow layers and translucent capes render again
- Wings keep their authored angle
- The lobby scene check works on Hypixel lobbies
- The wardrobe tab row no longer gets cut off by Redeem code
- Slow startups wait for main thread tasks instead of timing out
- The lobby wave reveal works with Argentum 1.1 and Celeritas 2.6
- Party voice stays on peer-to-peer until the EOS room is joined
- The LootBeams OneConfig card shows the LootBeams icon

## [2.6.1] - 2026-12-05

### Fixed

- Emote previews in the wardrobe and Marketplace show up again on 1.8.9

## [2.6.0] - 2026-12-05

### Added

- You can choose the order your capes show in. PolyPlus, Minecraft, OptiFine, MinecraftCapes, Cosmetica, Wynntils and other cape mods each keep their own cape, and the first one in the order with a cape is the one that shows. PolyPlus stays first unless you turn it off, and your elytra uses the same cape
- Cosmetica capes appear on the Capes page, and you can equip or unequip them there while signed in to Cosmetica
- On 1.8.9 with Cera, the Capes page can open OptiFine's cape editor already signed in. Your cape updates when you come back to the game
- Your Wynntils cape appears on the Capes page
- Lobby avatars show the Female Gender Mod or Feminine Gender Mod body layer, for friends who use its cloud sync too
- Outfits in the wardrobe can be favourited with the star that shows on hover. Double-clicking an outfit wears it, and double-clicking its name renames it
- Gift codes can be redeemed in the wardrobe or the Marketplace. The cosmetics show up in your wardrobe right away
- Customizing a Superflat world opens a PolyPlus screen with your layers, presets and the preset code on one page
- With e4mc installed, the World panel shows your world's e4mc address and a button to copy it
- With Emotecraft installed, its emotes show up in the emote wheel after your own wheels
- Clicking a light in the lobby turns it off or back on
- Your hide-GUI key (F1 by default) or the More menu hides the lobby interface so only the scene shows. Press Escape or click to bring it back
- The lobby avatar sometimes faceplants or sticks the landing when you drop it
- A Clock Format setting to show the clock widget in 12-hour or 24-hour time
- A Pause media setting that pauses music or videos while the pause menu is open and resumes them when you go back to the game. It's off by default
- With SoundTweaks installed, the sound settings have a button that opens it so you can set the volume of single sounds
- On 1.8.9 with Cera installed, Options has a Shader Packs button and Video settings has a Shader Packs tab

### Changed

- The Capes page has a new layout. It shows which cape is showing and who can see it, and lets you manage each provider's cape and set your cape order
- Capes from the Capes or Cape Provider mods show where they come from, like "OptiFine cape, through Capes"
- The media widget and Mute During Media work without EvergreenHUD
- Emotes face where you're looking instead of where your body points
- With reduced motion on, animations use short fades instead of cutting, and a held avatar still dangles a little
- The social menu animates when it closes, like the OneConfig menu
- With the lobby as your main menu, the server list button in the pause menu opens the OneClient server list
- The "Last played" world and the lobby's default world are the last world you played on this Minecraft version
- The lobby's Performance widget is hidden by default. If you already set up your lobby widgets, they stay as they are
- Spotlight no longer shows a flat player model when the camera can't move to you. The Player preview switch covers Full and Spotlight and is off by default
- The terms prompt says that declining only turns off Polyfrost's online features and that Minecraft multiplayer still works

### Fixed

- Switching accounts also updates friends, chat reports and telemetry
- The Capes mod's cape selector shows the account you switched to, with its skin and cape
- With WaveyCapes installed, the Capes mod's cape selector shows capes again
- WaveyCapes shows your PolyPlus cape, or no cape when PolyPlus hides it, instead of a cape from another mod
- When Mojang rate-limits cape requests, PolyPlus waits before trying again, and the Capes page says why a cape couldn't load
- PolyPlus's 3D cape stays visible when Wynntils' cosmetics feature is off
- Female Gender Mod settings you change in-game save after you've been in the lobby
- Emotes play in the Marketplace and wardrobe previews. Emote cards show the emote on your own skin, play it when you hover or select them, and no longer have a checkerboard background
- The wardrobe no longer shows a Sleep button for pets that can't sleep, like the Highland Cow
- Flashback's save dialog shows up after you leave a world with the lobby or PolyPlus menu
- The lobby no longer shows behind the mod menu after you switch to the OneClient v1 or vanilla main menu
- The OneClient watermark, its settings and the OneClient window title show even when you don't start the game from the OneClient launcher. You can turn off the window title in the Watermark settings
- Leaving a world with Smooth Loading Screen installed no longer crashes the game, and its loading screens show instead of PolyPlus's dark background
- OneConfig no longer shows up twice in the pause screen's More menu
- Fixed the lobby falling back to the vanilla title screen and pausing Sulkan shaders (#344)

## [2.5.4] - 2026-12-03

### Added

- A Lobby Effects setting with Auto, Full, Reduced and Off, in the lobby's Customize panel and in PolyPlus's settings. Auto uses Reduced on weaker graphics cards, and Off turns off the lobby's post-processing
- On first launch, Minecraft's GUI scale is set to fit your monitor's resolution

### Changed

- Reduced lobby effects are lighter on your graphics card. Blur, glow and depth of field render at a lower resolution, and whatever's in focus stays sharp
- Weaker graphics cards now get depth of field in the lobby
- Boot cosmetics fit over your skin's pants layer
- The GUI scale slider is no longer in onboarding

### Fixed

- The lobby now works with Litematica installed
- Sodium video settings that open a confirm screen, like Iris shader options, are now saved
- Answering the world backup prompt twice no longer crashes the game
- Stopping sounds no longer closes mod files, which broke other mods
- The memory check no longer stutters the game on launch

## [2.5.3] - 2026-12-02

### Changed

- Event tasks that need a linked Discord account now have a Link button that opens the Accounts panel

## [2.5.2] - 2026-12-02

### Fixed

- The game no longer crashes when joining a world if Windows Smart App Control blocks PolyPlus's renderer. Cosmetics that need it are turned off instead
- Chat text no longer draws over the emoji picker on 1.21.6 and newer
- The Decline button in the onboarding terms is no longer cut off
- Long names in the Wardrobe use the full width of the card before they're cut off

## [2.5.1] - 2026-12-01

### Fixed

- When linking Discord, you can now copy the link or open it again if your browser didn't open
- Hotwire no longer opens itself the first time you launch the game

## [2.5.0] - 2026-12-01

### Added

- Pets that follow you around, wander, play and rest
- Your pets can play with other players' pets. A Pet Play setting picks who they play with: Everyone, Friends Only or Off
- Emotes can have props, particles and sounds
- Some cosmetics let you pick a custom color palette. Each one keeps its colors, even when it's unequipped
- You can try on cosmetics in the Wardrobe and the lobby
- Owned cosmetics have Equip and Unequip buttons in the Marketplace, so you no longer have to open the Wardrobe to wear them
- The emoji picker accepts Discord short names, like :rofl:
- Events in the lobby. Each event has its own page of rewards, and some rewards ask you to finish a few tasks first
- A December advent calendar in the lobby, with a Christmas tree and gifts next to it. A new door is ready each day from December 1 to 24, and clicking a gift takes you to the board
- A soundboard for party voice. Add clips of up to 10 seconds (MP3, WAV, OGG or FLAC) in the new Soundboard tab, star your favorites and set a volume for each one, or hold a key to pick one from a wheel. OGG clips don't play on 1.8.9
- You can mute or turn down someone's soundboard just for yourself, and the party leader can mute it for the whole party. Their voice isn't affected
- Noise suppression for your mic, with a strength slider
- Echo cancellation, which keeps what your speakers play out of your mic. It's off by default
- Automatic mic sensitivity, on by default for new players
- A mic level meter, a sensitivity slider and a mic test in the voice settings
- Push to mute
- The party list shows when someone has a poor voice connection
- Voice can read out when people join or leave (not on 1.8.9)
- Onboarding asks whether the OneConfig keybind should open the Mods Menu or the HUD Editor first
- Hotwire and LootBeams have icons in the mods list
- A Share Performance Stats setting, on by default. It sends your in-game FPS, basic hardware info (CPU, GPU and RAM), video settings and installed mods to OneClient so performance problems get caught and fixed. If spark is installed, it also sends a one-minute profile while you're AFK. Nothing is sent unless you've allowed online services
- Controller support with Controlify. The lobby, onboarding, wardrobe, social windows and pause screens all work with a gamepad, and the emote and ping wheels follow the right stick. B switches between your emote wheels while one is open. In the lobby, Y lets you answer party invites and join requests
- Controlify controls for opening Socials and the Wardrobe, the emote wheel, pings and party voice. Opening Socials or the Wardrobe and the voice toggles can also go in Controlify's radial menu
- Duo emotes: ask another player to do an emote with you. They can accept or decline with a keybind, and a Duo Emote Requests setting picks who can ask you

### Changed

- Cosmetics are now rendered in Rust by Polyfrost's plus-renderer, so they're slightly faster and look the same as on the website and in the launcher
- The emoji picker is sorted by category
- Wardrobe cards show how many items are bundled instead of how many variants there are
- If the OneClient Menu fails to load, its button stays greyed out until you restart
- Sentry crash reports no longer send your computer name
- Store cards show the live preview, like the Wardrobe does, instead of playing an animated clip when you hover over them
- The lobby play card reopens on the tab you last used
- The Compact pause screen has a Mods button
- The HUD Editor shows the OneClient logo in the middle
- Needs OneConfig 1.10.0 and PolyCompose 3.1.0

### Fixed

- Fixed the lobby UI staying hidden when using Iris shaders
- Fixed emojis not showing in social and instance chat
- Fixed Marketplace card previews not loading
- Fixed your own cape showing in the store preview while the previewed cape loads
- Fixed PolyPlus keeping Dynamic FPS at full frame rate while the game is minimized
- Fixed holes in the Shield Height preview during onboarding
- Fixed lobby scenes with invalid block entities, like the lush cave
- Intentional throws from Hotwire are no longer sent to Sentry
- Fixed emoji vanishing from message notifications. They now show as short names, like :smile:
- Fixed a crash when joining a world on 26.1 and newer if the lobby couldn't load some items
- Fixed the OneClient badge not showing on you while you appear offline

## [2.4.1] - 2026-11-25

### Changed

- Ping markers and the party voice HUD get player faces from PolyCompose's shared skin cache
- Needs PolyCompose 3.0.7
- Onboarding no longer recommends turning off motion blur when the main menu FPS is low
- Skipping onboarding leaves your PolyBlur settings as they are

### Fixed

- Fixed lobby music starting late and without fading in when another mod loads sounds in the background (like RSLS)
- Fixed lobby music sometimes not playing again after leaving the lobby during the startup sound
- Fixed the emoji picker ignoring left clicks on 26.3
- Social toasts now update with the sender's name once it loads

## [2.4.0] - 2026-11-23

### Added

- Village lobby scenes sometimes have 2 or 3 stray cats playing near your party (not on 1.8.9)
- You can drag your lobby avatar up to 10 blocks away and drop it. It gets back up, runs back to its spot and waves

### Fixed

- Fixed pings landing away from the crosshair when using Freelook
- Fixed the resource pack menu lagging the game when your resource pack folder has unzipped packs in it
- Fixed lobby scenes captured above or below normal world height failing to load. You can no longer capture a scene there

## [2.3.2] - 2026-11-23

### Fixed

- Fixed your nametag showing behind the avatar on the pause screen
- Fixed cosmetics made of several parts splitting apart on the body
- Fixed resource pack icons missing in the pack menu on 1.8.9
- Fixed the disconnect button being labelled "Flashback"
- Fixed the old panorama showing behind the disconnect screen after being kicked; it now shows the lobby
- Fixed the lobby scene erroring and closing when starting a world from the lobby

## [2.3.1] - 2026-11-22

### Fixed

- Fixed pings on players and mobs following them through walls. A ping now moves with its target only while the target is on your screen and in plain sight, and stays where you last saw it otherwise
- Fixed pings tracking targets that are invisible, in spectator mode or past your render distance
- Fixed being able to ping players and mobs past your render distance

## [2.3.0] - 2026-11-21

### Added

- A switch to hide the OneClient section from the OneConfig sidebar. Those settings stay in the Mods tab and Minecraft's options

### Changed

- Updated to OneConfig 1.9.0, which needs PolyCompose installed
- Scrolling in OneClient's menus moves the same distance as in OneConfig
- The menu music and startup sound are 5 dB louder
- Minecraft's Reduce FPS setting switches from AFK to Minimized, so it no longer caps your FPS while you're away from the keyboard
- Socials messages show the time the way your system clock does, in the lobby and in game

### Fixed

- Fixed the connection status text and progress bar sitting off center
- Fixed the Add Server screen rejecting addresses with spaces at the start or end
- Fixed the lobby world vanishing into the sky a few seconds in when using Iris shaders on 1.21.1 and 1.21.4

## [2.2.0] - 2026-11-19

### Added

- Added a World Options screen on every version
- Added a Reconnect button to the screen you see after losing connection to a server
- Added a switch to stop the warning about resource packs made for another Minecraft version

### Changed

- The OneClient watermark can be dragged around while your inventory is open
- Clicking your player on the main menu opens the Wardrobe
- Sliders in OneClient's menus now click when you let go of them
- Animated cosmetics play their preview when you hover over them in the store
- Free carts skip the checkout page
- Some mods have plainer names on their cards, like Screenshots, Block Highlight, Damage Tint, Text Shadows and Nick Hider
- Argentum Extras, Sarcio and Cera options now show up in Settings on 1.8.9
- Resource packs with a custom lightmap now light the 1.8.9 lobby if you have Cera
- Unlimited framerate on 1.8.9 is really unlimited now, even when another mod raises the slider's limit

### Fixed

- Fixed your player on the pause screen breaking on servers whose resource pack changes player rendering, like CubeCraft
- Fixed cosmetics sitting too low while sneaking with OverflowAnimations' 1.7 sneak
- Fixed onboarding changing your GUI scale when GUI Slider is installed
- Fixed the lobby not loading when Picture Mode is installed

## [2.1.6] - 2026-11-18

### Added

- Added a search bar to Settings
- Added a Social menu size setting, and the Social menu is smaller by default
- Added switches to turn off the vignette in the lobby and on the pause screen
- Added a switch to turn off the Classic pause screen's opening animation

### Changed

- You can pick up your player in the lobby by holding or dragging them, then let go to drop them
- Herobrine now plays a cave sound when he shows up
- Every setting in Settings now has a button to reset it to its default
- Renamed the Keyboard tab in Controls to Keybinds
- The tab bar in Settings shows a scrollbar when the tabs don't fit
- The FOV slider is back on 1.8.9 when Argentum is installed
- OneClient's settings pages are now in the OneConfig sidebar, and the vanilla Options screen has a button that opens them
- Custom screens now tell you where to switch back to the vanilla screen
- Direct connect, Refresh and the other server actions on the Multiplayer screen are now buttons in the header instead of a menu
- Pause screen widgets can now sit in the top right or bottom left on the Classic and Compact styles
- Classic now comes before Vanilla in the pause style list
- OneConfig's keybind (Right Shift by default) opens OneConfig in the lobby
- The Socials keybind now defaults to Shift + `
- Server resource packs now show a loading screen while they load instead of freezing the game

### Fixed

- Fixed the pack screen getting stuck after pressing Original Pack Screen in Packed Packs

## [2.1.5] - 2026-11-18

### Fixed

- Fixed hard crash with wWaypoints again

## [2.1.4] - 2026-11-18

### Changed

- Improved lobby rendering performance

### Fixed

- Fixed hard crash with wWaypoints
- Fixed FPS limit not working sometimes

## [2.1.3] - 2026-11-18

### Changed

- Skipped narrator blocking startup dialog

### Fixed

- Fixed FOV setting / other Sodium mods not showing in OneClient video settings
- Fixed major FPS regression with ModernFix
- Fixed getting stuck in resource packs menu
- Fixed cosmetics not showing on offline servers

## [2.1.2] - 2026-11-18

### Fixed

- Fixed the main menu crashing on 1.21.10 and 1.21.11

## [2.1.1] - 2026-11-18

### Added

- Added generic names for mods in the OneConfig mod list, such as Motion Blur for PolyBlur and Toggle Sprint for PolySprint

### Changed

- Vignette Tweaks now starts disabled on new installs

## [2.1.0] - 2026-11-17

### Added

- Video settings has tabs for Sodium, Iris and Argentum, and Sodium add-ons can add their own pages
- Controls shows a map of your keyboard, and OneConfig shortcuts can use key combos like Ctrl+K
- Resource packs can be sorted into folders, dragged around and saved as profiles. Packed Packs works with it
- You can pin servers to the lobby home page and group them into folders
- You can customize the lobby and give each server its own scene. The main menu toggles moved here
- Realms show up on the lobby's Multiplayer page
- The lobby dock has a music button, and the top right has a Discord button
- Added a Classic pause screen style. It has the OneClient look with vanilla's button layout, and a row for Social, Wardrobe, Host, Mods and More below it
- You can pick a separate pause screen style for when the game pauses because you clicked out of the window
- Spotlight can keep panning the camera after its animation ends
- Added a clock widget that follows the time of day
- The main menu can use the vanilla panorama
- An optional notification tells you how long the game took to start
- Play Together tells you when a friend is on another version
- When Polyfrost's services have problems, you get a notification and the lobby shows a button to status.polyfrost.org
- On 1.8.9 you can switch the Options screen back to vanilla's centered layout

### Changed

- PolyPlus requires OneConfig 1.8.0
- The settings, resource packs, Create World, Edit World, connecting, loading and Realms screens use the lobby's style now. You can switch each one back to vanilla in settings or during onboarding
- The wardrobe was redesigned
- The lobby's Quit options are easier to find, and you can set Quit to need a second click
- The pause screen's Mods button opens OneConfig, and Mod Menu is under More
- "Classic pause menu" under More is renamed to "Vanilla pause menu"
- The account manager was rebuilt. You can link Discord from it, and it opens our server invite after you link
- Lobby and pause widgets were reworked
- Player previews follow your skin layer, cape and main hand settings
- Reloading resources from OneClient's screens shows the OneClient loading screen
- PolyPlus turns off Remove Reloading Screen (RRLS) if it's installed, where it used to refuse to launch

### Fixed

- Fixed the lobby being upside down with VulkanMod
- Fixed skins not refreshing after switching accounts
- Fixed your hand showing in the lobby with some mods and resource packs
- Fixed formatting codes in pause menu text
- Fixed Enter not opening Social after closing a popup
- Fixed widgets moving when you toggle one
- Fixed sign-ins being retried after Mojang rejected them
- Fixed sent friend requests showing under "Waiting on you"
- Fixed startup sounds with OneConfig's external sounds

## [2.0.11] - 2026-11-15

### Fixed

- Fixed external sounds mixin

## [2.0.10] - 2026-11-15

### Added

- Added mod icons for Tipper, Shield Status, Polydium, LambDynamicLights, ItemPhysic Lite and TNT Countdown

### Changed

- Used lighter lobby effects on weak and integrated GPUs
- Centered player heads and party buttons in the lobby's bottom bar

### Fixed

- Fixed skins not showing right away after changing them or switching accounts
- Fixed screens opened from the pause menu losing the pause menu background
- Fixed Cloth Config mods losing their settings when their config file is empty
- Fixed key remapping on 1.8.9 breaking mouse buttons and unusual keys
- The lobby recovers when a scene gets stuck loading instead of hanging the main menu

## [2.0.9] - 2026-11-13

### Fixed

- Fixed crashes with VulkanMod
- Fixed the lobby world not rendering with VulkanMod

## [2.0.8] - 2026-11-12

### Added

- The lobby dock shows finished spark links
- The lobby footer shows the PolyPlus version

### Changed

- Brought back the chat as picker in the in-game social window

### Fixed

- Fixed the boss bar not appearing with BetterF3 (upstream issue)
- Fixed issues with super long social lists
- The lobby keeps its entities with EntityCulling 1.12
- The pause screen shows client translations instead of server resource pack glyphs

## [2.0.7] - 2026-11-12

### Added

- Added a separate lobby music volume, also in the scene picker
- Added an option to mute the lobby music while the game is in the background
- Conversations can be hidden and players blocked from any social menu
- Clicking the copyright text opens the credits
- Clicking the lobby's social prompt opens Social

### Changed

- Redesigned the Servers page with compact server cards and a simpler top bar
- The Servers menu shows other mods' multiplayer screen buttons
- Server MOTDs fit the same way the vanilla server list does
- Turned the lobby's scene button into a small dock with spark profiling and health reports
- Brought back the main menu panorama option
- The lobby and main menu scale with OneConfig's UI scale
- The pause screen's More menu opens next to its button
- Tab focus wraps around in the menus, and keyboards can reach the pause More menu
- The onboarding's reduced motion setting applies to OneConfig right away
- Stopped showing the server's address on the pause screen
- Direct joins show their hostname instead of "Minecraft Server", and raw IPs are never shown
- Full is listed first in the pause screen styles
- The lobby pages use underline tabs
- The lobby music slider can be used with the keyboard

### Fixed

- Fixed the 1.8.9 lobby sometimes flickering purple
- Fixed menus ignoring custom theme corners
- Fixed unreadable text on light themes and light accents
- Fixed the pause media widget taking a while to show the current song
- Fixed EvergreenHUD's hidden media buttons reacting to clicks in the main menu
- Fixed long messages getting cut off in the lobby chat popup
- Fixed compatibility with FireClient
- Custom and palette themes are kept when switching between light and dark
- Play Together sends the saved server name
- Server names in brackets are no longer treated as IP addresses
- Fixed the 1.8.9 server list leaking featured rows

## [2.0.6] - 2026-11-12

### Added

- Added a Player preview switch to the Full pause screen
- The pause screen shows your linked mod's menus

### Changed

- Renamed the pause screen styles to Spotlight and Full

### Fixed

- Fixed the macOS notch leaving a bright strip at the top of the lobby
- Fixed render distance staying low after joining a world with Smooth Join
- Fixed the lobby not loading with mods like Simple Discord Rich Presence
- Lobby scenes no longer fire Fabric's world join event

## [2.0.5] - 2026-11-12

### Fixed

- Fixed the panorama being drawn before its textures load
- Fixed pause-menu playtime source
- Fixed player preview rendering wack on 26.1.2

## [2.0.4] - 2026-11-12

### Fixed

- Fixed crash when vitrail packs are loaded

## [2.0.3] - 2026-11-12

### Changed

- Remove Reloading Screen (RRLS) is now disabled automatically instead of blocking launch

### Fixed

- The lobby scene waits until resource reloads finish
- Prefixed account accessors to avoid clashes with other mods
- Skipped worldgen presets when the lobby falls back to vanilla data
- Gave the 1.21.1 player preview a stand-in local player
- Kept the Spatial GUI mod off the lobby screen
- Stopped other mods from moving the lobby camera
- Stopped the lobby rechecking every resource pack file each tick

## [2.0.2] - 2026-11-11

### Added

- Added a fallback for lobby scenes when other mods break their data

### Changed

- Improved lobby loading and compatibility with other mods

### Fixed

- Fixed lobby UI, name tags, and avatar clicks under the macOS notch
- Fixed a lobby crash with Sodium on Vulkan and a pause camera crash for scaled-down players
- Fixed tour clicks and downloaded sounds when RRLS skips the loading screen
- Fixed lobby blur and depth-of-field rendering issues

## [2.0.1] - 2026-11-11

### Changed

- Minor optimizations in font rendering emojis / OneClient logo
- Updated the day lobby music

## [2.0.0] - 2026-11-11

### Changed

- Complete visual overhaul of OneClient main menu, pause menu, and all GUIs

### Fixed

- Fixed compat with Simple Voice Chat
- Fixed OneClient badge / emojis on 1.8.9

## [1.4.8] - 2026-11-10

### Added

- Added compatibility with the OpSec mod

### Changed

- Hypixel is now also detected through the Hypixel Mod API and the server brand
- wWaypoints' sneak and sign modifications are still off by default, but are now only blocked on Hypixel and can be turned back on elsewhere
- Polydium is no longer included in Poly+. If you are using the OneClient launcher or modpack, it will be automatically downloaded when you update. Otherwise, you can download it manually from [Modrinth](https://modrinth.com/mod/polydium) or [CurseForge](https://www.curseforge.com/minecraft/mc-mods/polydium)

## [1.4.7] - 2026-11-10

### Changed

- Skipped compose state read in CapeResolver.decide
- Updated Polydium to 1.4.0

### Fixed

- Fixed minor FPS regression with emoji rendering on 1.8
- Fixed menu gradient texture leak

## [1.4.6] - 2026-11-08

### Changed

- Updated Polydium to 1.3.2
- Polydium: Reduced per-frame allocations with Entity Culling's block entity checks
- Polydium: Improved frame pacing on macOS when Slipstream is installed
- Polydium: Reduced CPU stalls on the Vulkan backend by allowing a third frame in flight
- Polydium: Stopped the log spam when mods poll unbound keybinds
- Polydium: Backported performance improvements from 26.2 to 26.1.2 and 1.21.11
- Polydium: Dropped items now reuse their render state between frames

### Fixed

- Fixed pause menu icons not loading
- Polydium: Fixed the automatic Vulkan switch never turning on, since the GPU check ran too early in startup to see the GPU
- Polydium: Fixed text caching falling behind when a frame draws more text than the cache holds, such as rooms full of signs
- Polydium: Fixed VRAM growing with every Iris shader or resource reload on 26.3
- Polydium: Fixed depth corruption on the Vulkan backend at small window sizes with post effects that read the main depth buffer
- Polydium: Fixed a crash with Sodium 0.9.3-beta.2 and above

## [1.4.5] - 2026-11-06

### Added

- Added automatically joining a world invite when OneClient launches the game for it

### Changed

- Big FPS

### Fixed

- Fixed FPS capping to 260 instead of unlimited

## [1.4.4] - 2026-11-04

### Changed

- Updated Polydium to 1.2.4

### Fixed

- Polydium: Fixed a crash on the Vulkan backend with mods that rely on OpenGL keeping the previous transforms bound, such as Teamviewer (Hoplite)
- Polydium: Fixed a crash when opening the OneConfig menu on the Vulkan backend ("Cannot wait on a fence for the current submit")

## [1.4.3] - 2026-11-03

### Changed

- Updated Polydium to 1.2.3

### Fixed

- Polydium: Fixed a crash on some GPUs when joining a world for the first time or hovering the Vulkan graphics API option

## [1.4.2] - 2026-11-02

### Changed

- Updated Polydium to 1.2.2

### Fixed

- Polydium: Fixed Graphics API switching away from Vulkan when it wasn't supposed to
- Polydium: Fixed compatibility with Sodium FPS Cap Fix and Not Enough FPS
- Polydium: Fixed a crash on Vulkan with GPUs that lack push descriptor support, such as older AMD APUs

## [1.4.1] - 2026-11-02

### Changed

- wWaypoints' sharing backend toasts are now only hidden for users who don't have access to its paid waypoint sharing feature
- This also hides the connection attempts exhausted toasts, which weren't hidden before
- The installed mods comparison against the OneClient modpack no longer downloads the modpack itself from Modrinth
- Updated Polydium to 1.2.1
- Polydium: Polydium can now be disabled entirely using the `-Dpolydium.disableAll=true` JVM argument

### Fixed

- Fixed skins not changing correctly
- Fixed the pause menu's Settings button opening the mod list instead of the full settings
- Polydium: Fixed the "Unlimited" FPS limit being capped at 260 on 1.21.11 and below
- Polydium: Fixed a crash on launch and broken post-processing effects with VulkanMod
- Polydium: Fixed game inputs being bricked after a resource reload if Hide Reload Overlay is enabled with kennytvs-epic-force-close-loading-screen-mod-for-fabric installed
- Polydium: The VulkanMod notice is no longer shown on Minecraft versions where Polydium doesn't have a Vulkan backend

## [1.4.0] - 2026-10-30

### Added

- Added a panel beside the pause menu with a player preview, Social, Wardrobe, Host World, Settings and playtime
- Added an optional Poly+ pause menu, enabled in the Main Menu settings

### Changed

- Updated Polydium
- Poly+ will now stop a single malformed language file from a mod or resource pack blocking the game from switching to that language
- The main menu account switcher now opens a dedicated screen for adding and managing accounts
- Changed wWaypoints toast titles to always mention wWaypoints
- wWaypoints' toggle sneak is no longer forcibly disabled – a patch stops it from flagging anticheats

### Removed

- Removed wWaypoints toasts for its sharing backend dropping and reconnecting

### Fixed

- Fixed Poly+'s icon being cut off in Mod Menu and launchers
- Fixed the main menu account dropdown running off the bottom of the window when there are many accounts
- Fixed Escape closing the onboarding screen on 1.8.9

### Security

- Cosmetic downloads are checked against their SHA-256 hash
- Cosmetic download and extraction sizes are capped per type
- Cosmetic archive entries outside the cosmetic folder are rejected

## [1.3.15] - 2026-10-26

### Added

- Added a warning when installed mods are on the known-bad list
- Polydium: Added HUD caching to Xaero's Minimap
- Polydium: Added a VulkanMod notice

### Changed

- Replaced the sensitivity button in Controls with a Pylon raw input toggle
- Title screen icons now follow your theme preference
- PolyPlus now requires Fabric Language Kotlin 1.14.1 or newer
- Updated Polydium to 1.1.9
- PolyPlus is now licensed under the GPL

### Fixed

- Fixed login failing with `NoSuchMethodError` when another mod ships an older kotlinx.coroutines
- Polydium: Fixed Punchy's performance issues

## [1.3.14] - 2026-10-25

### Fixed

- Polydium: Fixed OpenGL error spam from `glFlushMappedNamedBufferRange` on 26.2 (#10)
- Polydium: Fixed a dark square appearing below the player with OverflowAnimations' legacy sky (#13)
- Polydium: Fixed a crash when exporting Flashback replays on the Vulkan backend with Sodium

## [1.3.13] - 2026-10-24

### Changed

- Updated the order of mods

### Fixed

- Fixed crash with PolyPlus removing stream keybinds on 1.8.9
- Fixed cosmetics not reloading on the title screen after disconnecting

## [1.3.12] - 2026-10-23

### Changed

- Polydium: Lowered Vulkan requirements, allowing it to run on more hardware (mirrors 26.4-snapshot.1)
- Polydium: Polydium now only falls back from Vulkan after crashes that are actually Vulkan-related

### Fixed

- Fixed the game failing to start because Poly+ required an unreleased version of OneConfig
- Polydium: Fixed automatic Vulkan switches not working
- Polydium: Fixed broken leaf textures with ModernFix (#6)
- Polydium: Fixed initial startup lag (#7)
- Polydium: Fixed Sodium Extra's resolution reducer applying on non-Retina displays (#5)
- Polydium: Fixed sky optimizations conflicting with Skyboxify
- Polydium: Fixed a crash with Impact Frames when attacking on Polydium's Vulkan backend on 1.21.11/26.1
- Polydium: Fixed a long freeze when leaving water with Skyboxify custom skies

## [1.3.11] - 2026-10-23

### Added

- Added outfits, skins and an outfit switcher to the wardrobe
- New players get eight starter outfits
- Added an emote wheel editor with multiple wheels and a warning for keybind conflicts
- The wardrobe shows Minecraft capes and can override them
- Wardrobe items have variant swatches, card menus and a popularity sort
- 1.8.9: Added function key and drop modifier keybinds
- 1.8.9: OptiFine capes show when Cera is enabled

### Changed

- The cosmetics screen is now the Wardrobe, with the store merged into it and a keybind to open it

### Fixed

- Fixed the game freezing after loading a few worlds in the same session
- Fixed onboarding not scaling with the GUI scale
- 1.8.9: Fixed Mojang capes not showing
- 1.8.9: Fixed skins not refreshing after switching accounts

## [1.3.10] - 2026-10-17

### Fixed

- Fixed a crash with Cubes Without Borders when using a custom fullscreen resolution with Vulkan
- Fixed the game getting stuck on "Preparing for world creation" with Vulkan on 1.21.11 when there are no singleplayer worlds
- Fixed a crash with Xaero's Minimap's entity radar set to icons on Polydium's Vulkan backend on 1.21.11/26.1

## [1.3.9] - 2026-10-16

### Changed

- Improved compatibility with other mods that modify the same game, Sodium or Iris code as Polydium

### Fixed

- Fixed a crash on launch with Vulkan on 26.1 when using Sodium 0.8

## [1.3.8] - 2026-10-15

### Fixed

- Fixed crashes and title screen hangs on Vulkan with mods that add custom texture formats, such as Skyblocker
- Fixed depth-tested entity glow from mods such as Skyblocker and SkyHanni showing through walls with Vulkan on 1.21.11 and 26.1
- Fixed an "Out of stack space" crash on launch with Vulkan on 1.21.11 on some GPUs, mainly NVIDIA

## [1.3.7] - 2026-10-15

### Fixed

- Fixed sodium extra macOS reduced resolution

## [1.3.6] - 2026-10-15

### Fixed

- Fixed scissors on Vulkan 26.1/1.21.11

## [1.3.5] - 2026-10-15

### Added

- Vulkan on 1.21.11/26.1.2

### Fixed

- Fixed mod card for 3dSkinLayers/WaveyCapes

## [1.3.4] - 2026-10-14

### Fixed

- Fixed account switcher saving at wrong location

## [1.3.3] - 2026-10-13

### Fixed

- Fixed random crash when reloading resources on Minecraft 26.3

## [1.3.2] - 2026-10-13

### Fixed

- Fixed crash on launch with VulkanMod

## [1.3.1] - 2026-10-13

### Fixed

- Fixed graphical glitches with Iris (26.2) and textures (1.21.8-.11)

## [1.3.0] - 2026-10-13

### Changed

- ~20% FPS improvements with Polydium beta
- Put Polydium in mod list

## [1.2.60] - 2026-10-13

### Added

- Added icons for BetterHurtCam and PolyFullbright

### Changed

- ~20% FPS improvements

### Removed

- Stripped away the Legacy 3D Skin Layers mod icon

## [1.2.59] - 2026-10-11

### Fixed

- Fixed not being able to get past onboarding

## [1.2.58] - 2026-10-11

### Added

- Added support for the 1.8.9 versions of WaveyCapes and 3D Skin Layers

### Changed

- 3DSkinLayers, WaveyCapes, and LambdaBetterGrass are off by default
- Onboarding sorts mods alphabetically
- 1.8: The panorama is drawn behind the loading screen
- 1.8: Changed client brand to OneClient
- Improved compat with our mixins
- Onboarding stays in sync with mod toggles

## [1.2.57] - 2026-10-06

### Added

- The 3D Skin Layers onboarding card supports LegacySkinLayers on 1.8.9

### Fixed

- Fixed padding in quick play when no servers

## [1.2.55] - 2026-10-06

### Fixed

- Fixed compatibility with PolyNametag

## [1.2.54] - 2026-10-06

### Changed

- Force-disabled wWaypoints 0.8.1's Toggle Sneak and its indicator, which its server opt-out no longer covers despite still triggering anticheat flags
- Extended wWaypoints compatibility to Minecraft 1.21.1 to 1.21.10, which wWaypoints supports as of 0.8.1
- Improved compatibility with other mods that adjust anvil item names or sign text, such as wWaypoints
- Hid wWaypoints 0.8.1's server restriction toast when the server only disables features Poly+ already disables

### Fixed

- Fixed sign and anvil probes being able to detect hidden mods through translation fallbacks with arguments or resource packs that translate their keys

## [1.2.53] - 2026-10-05

### Changed

- Block highlight onboarding shows a grass block

## [1.2.52] - 2026-10-04

### Fixed

- Fixed screens with a live player preview, such as the main menu, never showing up on macOS on Minecraft 1.21.1 and 1.21.4

## [1.2.51] - 2026-10-04

### Changed

- Detected the OneClient SkyBlock modpack when comparing installed mods, instead of listing its SkyBlock mods as external mods
- Unbound wWaypoints' create waypoint key by default (also for existing users if you didn't change it from the default)

## [1.2.50] - 2026-10-03

### Fixed

- 1.8: Fixed VSync being on until next restart

## [1.2.49] - 2026-10-03

### Fixed

- Fixed the onboarding screen and OneConfig menus breaking with OneConfig 1.2.14

## [1.2.48] - 2026-10-02

### Fixed

- Fixed block highlight onboarding showing CBH defaults instead of vanilla on 1.8.9

## [1.2.47] - 2026-10-02

### Fixed

- Fixed crash with Iris

## [1.2.46] - 2026-10-02

### Added

- 1.8.9: Added Dynamic FOV and View Bobbing to Video Settings

### Changed

- 1.8.9: Disabled ItemPhysicLite by default

## [1.2.45] - 2026-10-02

### Changed

- Optimized vanilla's GpuBufferPool on 26.2+
- Optimized Iris, especially when no shaders are on
- Added various performance boosts

### Fixed

- Fixed wWaypoints memory allocations
- Fixed wrongly flipped players and swapped color channels

## [1.2.44] - 2026-10-01

### Added

- Ported to 1.8.9

### Changed

- Reduced stutter and memory churn from player previews in the cosmetics menu and main menu

### Fixed

- Fixed the main menu failing to load when a singleplayer world is corrupted
- Fixed the previous world staying in memory after leaving a server or changing dimension if the cosmetics preview had been opened in-game
- Fixed pets disappearing after changing dimensions or switching lobbies, and pets lingering after their owner unequipped them out of view
- Fixed every opened multiplayer screen staying in memory while featured servers were shown
- Fixed a failed or cancelled friends-hosting attempt keeping shared resource packs in memory and auto-publishing the next singleplayer world to a stale session
- Fixed cosmetics seen in the store or on other players staying in memory until disconnecting
- Fixed the first world joined staying in memory for the whole session when Mount Opacity is installed
- Fixed social and cosmetic events being processed twice, causing duplicate refreshes and extra network requests
- Fixed Social chat message history using more and more memory over long sessions
- Fixed the main menu using more memory each time it was opened and re-pinging the featured server every time
- Fixed memory building up when the game repeatedly creates crash reports for errors it recovers from
- Fixed Poly+ multiplayer connections dropping after switching Poly+ accounts or quickly rejoining a hosted world
- Fixed several smaller memory and resource leaks around server connections, Microsoft sign-in, P2P voice chat, tab list badges, player names, store images, the social overlay and the main menu panorama
- Fixed cosmetics on other players sometimes no longer updating after a failed request
- Fixed the purchase history tab constantly reloading

## [1.2.43] - 2026-09-30

### Changed

- Replaced animatium references with OverflowAnimations

### Fixed

- Fixed wWaypoints FPS issue whilst we wait for 0.8.1

## [1.2.42] - 2026-09-29

### Added

- Added freelook icon

## [1.2.41] - 2026-09-29

### Added

- Added dynamic lights to onboarding

### Changed

- Turned RGSS off by default
- Updated mod order to include freelook and dynamic lights

## [1.2.40] - 2026-09-29

### Changed

- The Epic Online Services (EOS) native library used for world hosting is now signed, which should reduce issues with Windows Smart App Control

## [1.2.39] - 2026-09-29

### Fixed

- Fixed minor FPS issues

## [1.2.38] - 2026-09-29

### Added

- Cosmetic visibility options
- Main menu footer toggle
- Main menu overlay toggle

### Fixed

- Fixed onboarding UI dying

## [1.2.37] - 2026-09-28

### Changed

- Updated mod order list

## [1.2.36] - 2026-09-28

### Added

- Added new mod icons

## [1.2.35] - 2026-09-28

### Added

- Added onboarding for CustomBlockHighlight
- Added mod icon for PolyPlus mod cards
- Quick play shows singleplayer worlds

### Fixed

- Fixed compat with ExploitPreventer

## [1.2.34] - 2026-09-26

### Removed

- Removed Animatium custom item offset from onboarding and reset it for existing users

### Fixed

- Fixed Poly+ not asking you to accept the Terms of Service and Privacy Policy again after they were updated
- Fixed the modpack comparison in game logs listing nearly every mod as removed on OneClient
- Fixed wWaypoints' bannable features not being properly disabled, causing issues with sneaking and signs on some servers

## [1.2.33] - 2026-09-24

### Fixed

- Fixed messages containing emoji not being compacted by Chat Patches and Chat Tweaks
- Fixed cancelling Microsoft sign-in showing a cancellation error
- Fixed cover images that were still loading when leaving a screen never loading again until restart
- Fixed top row of player preview being faded, causing it to appear weirdly cut off
- Fixed world hosting and joining through Poly+ no longer working after about an hour or a brief connection drop until the game was restarted
- Fixed Poly+ giving up on reconnecting after being offline for more than a few minutes
- Fixed hosting a world for friends silently doing nothing when Poly+ couldn't start the session, such as while offline. The error is now shown instead
- Fixed friends sometimes failing to join a world you're hosting through Poly+ and timing out instead
- Fixed a Poly+ hosted world connection carrying on after a packet was lost, which could desync players or kick them with confusing errors. They are now disconnected with the actual reason
- Fixed players without Poly+ being unable to join worlds hosted by a Poly+ user, such as through e4mc or Essential
- Fixed pets crashing the game on Minecraft 1.21.4, 26.2, and 26.3
- Fixed Poly+ crash reporting replacing the real cause of a crash with its own error in some cases

## [1.2.32] - 2026-09-22

### Fixed

- Fixed the RAM advisor slightly negatively affecting performance

## [1.2.31] - 2026-09-21

### Fixed

- Fixed the RAM advisor sometimes telling you to lower your RAM allocation too much

## [1.2.30] - 2026-09-21

### Changed

- Disabled "Block Useless Perks" in IQ Addons by default for new and existing users (if you turn it back on it will stay enabled)
- Also disabled Remove Reloading Screen's missing texture substitution on 26.2+ Vulkan to stop more crashes
- Force-disabled wWaypoints' bannable "Stay Sneaked in Containers" option and blocked it in Exploit Preventer so it is safe to play with it on servers
- PolyPlus now disables Minecraft's narrator while muted by default to avoid unexplained lagspikes (can be disabled in the config)

## [1.2.29] - 2026-09-18

### Added

- New panorama for 26.3

## [1.2.28] - 2026-09-18

### Added

- Onboarding shows where each mod keeps the settings it wrote

## [1.2.27] - 2026-09-17

### Added

- Added more information in logs for debugging (#112)

## [1.2.26] - 2026-09-16

### Added

- Added animated cape support

### Fixed

- Fixed player preview disappearing on pop-ups

## [1.2.25] - 2026-09-16

### Fixed

- Fixed keybinds on 26.3

## [1.2.24] - 2026-09-16

### Added

- Added support for Minecraft 26.3
- New onboarding for several mods and brightness

### Changed

- Cosmetics now support animated textures
- The RAM advisor now detects memory pressure caused by swapping
- Cosmetics, the main menu buttons and world hosting now require accepting the Terms of Service

### Fixed

- Fixed authentication breaking when joining a server for the first time
- Fixed accounts being marked as expired when their expiry could not be read
- Fixed unrelated connections being blocked by the online services consent

## [1.2.23] - 2026-09-13

### Changed

- PolyPlus now force disables RRLS on 26.2+ Vulkan to prevent a GPU crash (https://github.com/dima-dencep/rrls/issues/254)

## [1.2.22] - 2026-09-12

### Fixed

- Fixed not being able to buy cosmetics

## [1.2.21] - 2026-09-10

### Changed

- Realigned the mod order
- Put the emoji button in Chatting's button row

### Fixed

- Fixed stale p2p messing up next server join
- Fixed p2p world cheat enabling on 26.2

## [1.2.20] - 2026-09-10

### Fixed

- Fixed accidentally overwriting OneConfig theme

## [1.2.19] - 2026-09-10

### Added

- Added RAM advisor, helping you with lag spikes caused by memory issues
- Added recovery for Epic Online Services connection issues (for world hosting)

### Fixed

- Fixed log spam with group chats

## [1.2.18] - 2026-09-07

### Fixed

- Fixed EuphoriaPatches logs showing in main menu again

## [1.2.17] - 2026-09-06

### Fixed

- Fixed modernfix

## [1.2.16] - 2026-09-06

### Changed

- Changed modernfix defaults
- Improved sponsored main menu thing design

## [1.2.15] - 2026-09-06

### Added

- Main menu card for featured servers

## [1.2.14] - 2026-09-05

### Removed

- Killed the OneClient watermark

## [1.2.13] - 2026-09-05

### Added

- Added more EOS failure logs
- Emoji picker
- OneClient watermark
- Sponsored servers
- Unread message only filter

### Changed

- Replaced open to lan with host world

### Fixed

- Fixed WaveyCapes compatibility
- Fixed main menu crashes
- Fixed friend requests not updating

## [1.2.12] - 2026-08-26

### Fixed

- Fixed resizing issues

## [1.2.11] - 2026-08-26

### Fixed

- Fixed connection issues with multiplayer servers
- Fixed fullscreen not applying to Minecraft window sometimes

## [1.2.10] - 2026-08-24

### Fixed

- Fixed Sign Translation Vulnerability

## [1.2.9] - 2026-08-24

### Fixed

- Fixed being stuck on blur optimizing

## [1.2.8] - 2026-08-24

### Added

- Resource packs can override the panorama

### Fixed

- Fixed status handling visually
- Fixed stupid issues with p2p world disconnecting
- Used FramebufferRenderEvent rather than TickEvent
- Detected EOS stalling and fixed P2P connection issues

## [1.2.7] - 2026-08-22

### Added

- Added the group name to group message notifications

### Removed

- Dropped the dead emote wheel keybind

### Fixed

- Fixed defaults after Animatium's breaking changes and unbound Noxesium
- Fixed the main menu showing the player preview before entity renderers exist
- Stopped reporting crashes we catch and recover from
- Fixed the player preview render dispatch on 1.21.8 as well
- Fixed a half-written panorama cache being treated as complete
- Fixed cosmetic types disappearing when their stock check fails

## [1.2.6] - 2026-08-18

### Fixed

- Fixed player preview crash on 1.21.1

## [1.2.5] - 2026-08-17

### Changed

- Force-disabled bannable Debugify issues
- Force-killed Animatium toasts

### Fixed

- Mod Menu reports the actual mod count

## [1.2.4] - 2026-08-16

### Fixed

- Fixed certain capes not loading for other players
- Fixed log spam from EOS

## [1.2.3] - 2026-08-16

### Added

- Added support for new login params

## [1.2.2] - 2026-08-16

### Added

- Added JVM arg for API URL
- Group chats show player names and icons
- Vanilla/OneClient switch main menu button

### Changed

- Put special chats in separate category

### Fixed

- Fixed text input focus in socials menu

## [1.2.1] - 2026-08-15

### Changed

- Production backend is now always used outside development environment to prevent users from accidentally changing it and breaking things

## [1.2.0] - 2026-08-15

### Added

- Friends system
- World hosting
- Offline accounts can be added without a Microsoft account signed in
- Microsoft account sessions are refreshed automatically
- Simple Voice Chat works in hosted worlds
- Friends who join a hosted world get its resource packs
- Added offline invites and an option to turn off global chat

## [1.1.25] - 2026-08-13

### Added

- Offline accounts can be added without a Microsoft account signed in

## [1.1.24] - 2026-08-13

### Fixed

- Fixed the PolyPlus badge not showing on tab lists built from placeholder profiles
- Fixed crash reporting not recognising deliberate crashes with translated messages
- Fixed onboarding compatibility with Animatium 4.2

## [1.1.23] - 2026-08-10

### Changed

- Euphoria Patcher's in-game popup messages are hidden
- Long cosmetic card names are shortened, with the full name in a tooltip

### Fixed

- Fixed not being able to join servers that enforce chat signing if using a different account than the one you started the game with
- Fixed cosmetics always showing for the account you started the game with instead of your active account

## [1.1.22] - 2026-08-07

### Changed

- Filtered out more useless watchdog crash reports

## [1.1.21] - 2026-08-07

### Changed

- Non-crash events are no longer sent to Sentry at all
- The same crash from the same user will only be sent to Sentry at most once per hour

## [1.1.20] - 2026-08-06

### Changed

- Improved PolyBlur onboarding even further
- Put certain mods in the advanced mod card type

### Fixed

- Fixed minor misc. bugs

## [1.1.19] - 2026-08-06

### Changed

- Isolated our Sentry crash reporting implementation to prevent interference from other mods

### Fixed

- Fixed Fabric API not being declared as a dependency

## [1.1.18] - 2026-08-05

### Fixed

- Fixed websocket issues

## [1.1.17] - 2026-08-05

### Added

- Added a default mod order
- New motion blur onboarding menu
- Added "Panorama In All Menus": keeps the main menu backdrop behind every other menu
- Added "Custom Panorama" toggle to opt out of the PolyPlus panorama

### Changed

- Split PolyPlus config
- Zero-cost store items and carts show "FREE" instead of a price

### Fixed

- Fixed crash on 1.21.1 when registering the pet entity type
- Fixed misc websocket crashes
- Emoji suggestions no longer open on namespaced ids or while vanilla command completion is showing

## [1.1.16] - 2026-08-03

### Fixed

- Fixed aura cosmetics being visually stuck

## [1.1.15] - 2026-08-02

### Added

- Added compatibility with OneConfig 1.0.14

## [1.1.14] - 2026-08-01

### Fixed

- Fixed some excluded crash types still getting sent as postmortems

## [1.1.13] - 2026-08-01

### Added

- Added a workaround for Remove Reloading Screen crashing the game when switching from a newer Minecraft version to an older one

## [1.1.12] - 2026-08-01

### Added

- Added thread information to error reports to aid debugging

### Fixed

- Fixed some connection errors being sent to Sentry as fatal errors

## [1.1.11] - 2026-07-31

### Fixed

- Fixed exceptions from background threads being sent to Sentry as fatal errors

## [1.1.10] - 2026-07-31

### Added

- Added flashback button to main menu
- Added modmenu button to main menu
- Added realms to main menu
- Added an emote wheel

### Changed

- The e4mc hint shows as a hover tooltip
- Corrected punctuation in Mojang copyright

## [1.1.9] - 2026-07-31

### Added

- Added land, flying and shoulder pets
- Added a custom panorama on 1.21.11 and 26.2

### Changed

- Improved error and crash reporting to let us prioritize actual critical issues better
- The PolyPlus tab list indicator takes priority over VanillaHUD

### Fixed

- Fixed emojis overriding the text style

## [1.1.7] - 2026-07-29

### Changed

- Enabled Bobby Dynamic Multiworld by default

### Removed

- Removed Bobby's upgrade message on Hypixel

### Fixed

- Fixed the main menu player preview staying around outside the main menu (#46)

## [1.1.6] - 2026-07-28

### Changed

- Enabled Bobby Dynamic Multiworld by default

## [1.1.5] - 2026-07-28

### Changed

- Changed default avatar to Steve
- Cosmetics download in the background
- Redesigned the Terms of Service page
- The store is the first tab for players without cosmetics
- Turned off Animatium's `disableSwingOnUse` by default
- Brought back View Bobbing in the Sodium video settings

### Fixed

- Fixed tooltips capturing the cursor
- Fixed the session account not being listed in the account switcher
- Fixed the settings migrator running again after onboarding

## [1.1.4] - 2026-07-25

### Changed

- Changed default avatar to Steve

### Fixed

- Fixed tooltips capturing the cursor
- Fixed the session account not being listed in the account switcher

## [1.1.3] - 2026-07-24

### Added

- All versions: Added tooltips to main menu icons

### Changed

- All versions: Default blur settings are now applied adaptively based on measured FPS

### Fixed

- All versions: Fixed main menu theme change icon not working
- 1.21.8: Fixed increased title screen panorama blur not working
- 1.21.10–1.21.11: Fixed chat emoji features being partially broken (e.g. tab completion)

## [1.1.2] - 2026-07-23

### Changed

- Made GUI scale apply instantly to main menu

## [1.1.1] - 2026-07-23

### Changed

- Turned on keyboard-like movements on Controlify by default

### Fixed

- Fixed player preview on Vulkan 26.2

## [1.1.0] - 2026-07-22

### Added

- Added account switcher functionality

### Fixed

- Fixed player preview on 26.2
- Fixed the main menu player preview staying around outside the main menu (#46)

## [1.0.4] - 2026-07-20

### Fixed

- Fixed cosmetics showing on invisible players

## [1.0.3] - 2026-07-20

### Fixed

- Fixed PolyPlus version always reporting as 1.0.0

## [1.0.2] - 2026-07-20

### Fixed

- Fixed compat with WaveyCapes
- Fixed false Sentry errors
- Fixed GUI scale issues
- Fixed emoji shortcodes being applied to emojis sent by servers

## [1.0.1] - 2026-07-18

### Removed

- Removed Discord Rich Presence and the custom window icons

## [1.0.0] - 2026-07-18

### Added

- Initial release
