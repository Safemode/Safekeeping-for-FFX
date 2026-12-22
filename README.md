# Safekeeping For FFX 

This is an app I put together since the app I'd once used is no longer available on the Google Play Store - [Checklist for FFX](https://checklist-for-ffx.en.softonic.com/android?ex=RAMP-4479.1&rex=true)

Final Fantasy X is probably my all-time favorite game, so I figured rather than continuing to use that older app (that will probably no longer work at some point), I'd just put one together myself in case others are looking for a tracking app to use themselves.

## Full Transparency
I primarily used Claude Code for this app. I'm no programmer, and given this app is purely for information/tracking purposes, and the information is widely available over the life of the game and its iterations, I was okay with having it write just about all of the app.

The information inside the app comes from various online sources and community references.


## Google Play Release

The app is now publicly available on the [Google Play Store!](https://play.google.com/store/apps/details?id=com.safemode.safekeepingforffx)

Builds will continue to be released on Github in the [Releases page](https://github.com/Safemode/Safekeeping-for-FFX/releases)


## Closed Testing Releases

If you would like to join this testing, follow the steps below:

1. Join the Google Group - https://groups.google.com/g/safekeeping-for-ffx-alpha
2. Join the Testing Program - https://play.google.com/apps/testing/com.safemode.safekeepingforffx
3. Install the app in the Google Play Store - https://play.google.com/store/apps/details?id=com.safemode.safekeepingforffx

There can be a little bit of a delay between joining the Group/Program and showing available on the Play Store, so you may need to wait a little bit and then check again.

## Main Goals of this app

- Track progress of various things in the game
- Something relatively easy to use and has everything I'd need without needing to pull it up via web browser
- Easy to search within the app
- Utilize information from the official guide
- No Internet requirements (ideally screenshots will just be bundled inside the app so it can be fully offline-capable)
- No ads


### App Functionality

- Home - a progress card for each tracked list, with your overall total at the top. Tap Edit to reorder or hide cards, or Reset to put them back. The search box at the top searches every list at once; results show whether each item is found and open it in its list. With the phone held sideways or on a tablet, the cards flow into columns.
- Menu - Home, Favorites and the Missables Timeline sit at the top, and everything else is grouped into Collectibles, Party & Aeons, Blitzball, Endgame and Tools & Reference. Each group can be collapsed, and the tracked ones show their found count.
- Feedback - near the bottom of the menu, above Settings, and in Settings > About. Send an email, report a bug or suggest something on GitHub, or (on a Google Play install) rate the app. The app version, install source, Android version and device are filled in for you, and nothing is sent until you send it from your own email app or browser.
- Favorites - tap the star on any entry in any list to keep it here, gathered in one place and grouped by the list it came from. Tapping a favorite opens it where it lives, and the checkbox ticks it off without leaving Favorites. The Sphere Grid Planner and Mix Calculator are lookup tools rather than lists, so they have nothing to star.
- Missables Timeline - everything that can be missed or locked out, in the order you reach it in the story. Tick items off right here, or tap one to open it in its own list.
- Hide found - each tracked list, the Monster Arena and the Missables Timeline have a Hide found button once something on them is found. It's remembered per list and saved in backups. Something you tick stays visible until you leave the list, and the bottom of the list says how many are hidden.
- Al Bhed Primers and their locations
- Jecht Spheres and their locations
- Destruction Spheres for each Cloister of Trials
- Aeons, including the optional Anima, Yojimbo and Magus Sisters
- Celestial Weapons and their locations, grouped by weapon or in story order
- Overdrive Modes, tracked per character
- Ronso Rages for Kimahri and the targets
- Besaid Auroch Blitzball Team Key Techniques
- All possible Blitzball Recruits from other teams & free agents
- Dark Aeons & Penance (International / HD Remaster only)
- Trophies from the HD Remaster. These overlap the other lists, so they aren't counted on Home.
- All Weapon and Armor abilities
- List of Items
- Monster Arena tracking, along with their associated Gil cost, Common/Rare Steals, Win Items, Bribe Amount, and the item from that Bribe (if available). Each area shows how many of its fiends are fully captured, with a progress bar for the whole arena. Hold + to set a fiend straight to 10, with Undo.
- Mix Overdrive Calculator - Combine shows what two items make, and Find recipe lists every pair that makes a given item. Tapping a pair loads it into Combine.
- Sphere Grid Planner - a pan/zoom view of the full Standard (860 nodes) and Expert (805 nodes) Sphere Grids, switchable via the grid-type selector. Tap a node to activate it for the selected character, or long-press it to see its content and edit it (Clear Sphere customization). A setting switches this so a tap opens the node instead. Node edits are shared like the real grid, while each of the 7 characters tracks their own activated path. Either grid opens on the character you are viewing - the node they most recently activated, or where the game starts them if they have not begun. Each character remembers their own pan/zoom position on each grid after that, with buttons to jump back to where they are and to reset the view to the whole grid. A Legend button shows what each node's colour and icon mean. On a phone held sideways, the pickers, the path and replay bars and any node you open move into a panel beside the grid, so the grid keeps the full height. The panel also shows the selected character's stats and shortcuts to the Library, Import code, saving and sharing. The planner's ⋮ menu has the Library, saving, sharing and importing, the whole-grid actions, and the Tap to activate and Full node editor settings.
- Party plans - "Save as party plan" keeps every character's path in the order you took it, along with your node edits. Plans are kept in the Library (in the ⋮ menu), where you can view one step by step without changing your progress, rename, share or delete it. Make Live replaces your progress on that grid with the plan.
- Sharing - Share sends a plan, or your current progress, as either a short code to paste (it starts with `FFX:`, and a full 600-step plan is about 270 characters) or a `.sffx` file. Import code adds a code to your party plans and opens it for viewing; it never changes your progress until you choose Make Live. Codes from older versions still import.
- Sphere Grid Path Finder - long-press a node and choose "Path to here" to see the cheapest way there from where the selected character is, or "Path from here" to start somewhere else and then tap the destination. Back closes the planned path. Cost is counted in Sphere Levels the way the game counts them: one per new node, or one per four nodes the character has already activated. Choose Shortest (opens locks when that's shorter), Fewest keys (cheaper Key Spheres first), or No locks (only goes through locks that are already open), and see which Key Spheres the path needs.
- Paths - "Step through" walks a planned path one node at a time, showing what each node needs (which sphere activates it, or which Key Sphere opens it), without changing your progress. Save a path to the Library's Paths tab to step through it again later, rename it, or delete it.
- The planner remembers where you were - grid, character, planned path, any plan or path you were stepping through, and where each view was panned - if you leave the screen and come back.
- Character Status - a slide-up readout of what the grid in view has made of a character, swipeable across Attributes, Skills, Abilities, White Magic and Black Magic. Stats are each character's base values plus every activated node, with the in-game cap flagged once a stat maxes out, and each ability page shows what has been learned alongside what the grid still holds. Characters can be switched from inside the sheet without losing your place, and the grid is already showing whoever you picked last when you dismiss it.

### Files (.sffx)

- Sphere Grid plans and full backups are both saved as `.sffx` files. They're plain JSON inside, so they can be opened in a text editor. A backup starts with a line saying it's a backup of the whole app, not a single plan.
- Tapping a `.sffx` file opens it in Safekeeping. A backup goes to the restore prompt in Settings, and a plan goes to Import code in the Sphere Grid Planner. Nothing changes until you confirm.
- Android doesn't know the `.sffx` extension, so a downloaded one is usually handed to apps as an unknown file type. Because of that, Safekeeping can show up in "Open with" for other files Android doesn't recognize. It only opens `.sffx` files and tells you if you picked something else.
- Mail, chat and Drive usually keep the file type when you send a plan from the app, so tapping it there should open it in Safekeeping too.
- Picking a plan in Settings > Restore tells you it's a plan, not a backup. A plan or backup made by a newer version of the app says so instead of failing quietly.
- Backups from before 1.2.8 are `.json` files. They still restore from Settings > Restore.

### Screenshots

<details>
  <summary>Click to see screenshots</summary>
  <img src="screenshots/home.png" alt="Home Screen" width="200">
  <img src="screenshots/sidebar.png" alt="Sidebar" width="200">
  <img src="screenshots/al-bhed-primers.png" alt="Al Bhed Primers" width="200">
  <img src="screenshots/jecht-spheres.png" alt="Jecht Spheres" width="200">
  <img src="screenshots/celestial-weapons.png" alt="Celestial Weapons" width="200">
  <img src="screenshots/ronso-rage.png" alt="Ronso Rage" width="200">
  <img src="screenshots/monster-arena.png" alt="Monster Arena" width="200">
  <img src="screenshots/monster-arena-details.png" alt="Monster Arena Details" width="200">
  <img src="screenshots/sphere-grid.png" alt="Sphere Grid" width="200">
  <img src="screenshots/sphere-grid-character-status.png" alt="Sphere Grid Character Status" width="200">
  <img src="screenshots/sphere-grid-routes.png" alt="Sphere Grid Routes" width="200">
  <img src="screenshots/mix-calculator-combine.png" alt="Mix Overdrive Lookup" width="200">
  <img src="screenshots/mix-calculator-lookup.png" alt="Mix Overdrive Lookup" width="200">
  <img src="screenshots/favorites.png" alt="Favorites" width="200">
  <img src="screenshots/settings.png" alt="Settings" width="200">
</details>


### Settings

Settings are grouped into Game version, Appearance, Sphere Grid Planner, Your data and About.

- Game Version toggle since the Dark Aeons don't exist in the original NA PS2 release of the game, which hides appropriate irrelevant information
- Theme options - Light/Dark/OLED-friendly/Automatic
- Toggle to show/hide the help button - the button at the top right of screens that have tips (a list's notes, how a screen works), which opens them in a dialog instead of taking up room on the screen
- Toggle for Sphere Grid to have tap-to-activate. On by default for new installs; updating from 1.0.5 or earlier keeps whatever you had.
  - This will make it much faster to plan out a route if you're taking defaults. Long-press a node to get the editing options
- Full node editor - what a node can be rewritten into. Off offers only the spheres a max-stats plan uses (HP +300, MP +40 and the +4 attributes) and leaves ability nodes alone. On adds every other attribute value and all 85 abilities, and lets ability nodes be overwritten. This and tap-to-activate can also be changed from the planner's ⋮ menu.
- Backup and Restore - writes everything you've tracked to a single `.sffx` file (every checklist, your favorites, Monster Arena capture counts, Sphere Grid node edits and per-character paths, party plans, paths, and your settings, including how the Home cards are ordered, which are hidden, and which lists hide found items). You pick where it goes through the system file picker, so no storage permission is needed and the file can live in Downloads, Drive, or anywhere else. Restoring replaces what's in the app rather than merging, which is what makes it work for moving to a new phone or coming back after a reinstall. Backups are named `safekeeping-for-ffx-backup-<date>-<time>.sffx`.
  - Before 1.2.8, restoring a file that wasn't a Safekeeping backup could erase your progress. Update before restoring a backup.
- Progress Reset button - clears every checklist, favorite, capture count and Sphere Grid edit and path in one go. Party plans, saved paths and settings are kept.


### Credits

- Standard Sphere Grid layout data adapted from the [theroymind/ffx-helper](https://github.com/theroymind/ffx-helper) project.
- Expert Sphere Grid data, and corrections to the Standard grid, from the game-extracted data in [Grayfox96/FFX-Sphere-Grid-viewer](https://github.com/Grayfox96/FFX-Sphere-Grid-viewer) (MIT).
- Full third-party license notices are in [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

### To-Do
1. Add screenshots where possible to help locate items/people
2. Add detailed fiend locations for Monster Arena

