[日本語](README.md)

# SettingsLocker

![image](common/src/main/resources/logo.png)

A mod that lets the server decide client key bindings and options.

- Minecraft 1.21.11 (Forge / Fabric / NeoForge)
- Required on both server and client
- Fabric: requires [Fabric API](https://modrinth.com/mod/fabric-api) 0.139.5+1.21.11 or later

## Behaviour

- The server config is applied when a player joins
- Only the settings the server actually forced are restored when leaving or when they are unlocked. Anything else you changed stays
- Locked buttons, sliders and key entries are disabled. Forced values are put back if "Reset all" or anything else changes them
- Right-click a button to copy its setting path to the clipboard
- `key.debugF3+G` (chunk borders): `active: false` plus `value` forces them shown or hidden
- Locking `options.narrator` / `options.fullscreen` also disables Ctrl+B / F11
- Keys added by other mods can be locked. Options added by other mods can only be enabled or disabled
- Fabric: clients without this mod cannot join

## Differences in 1.21.11

Config files from earlier versions keep working.

- `options.graphics` (fast / fancy / fabulous): applied to the four settings it was split into (see-through leaves, weather radius, vignette, improved transparency). The graphics preset is disabled meanwhile and shows Custom (restored on leave)
- `options.graphics.preset`: can only be disabled (no forced value)
- `options.invertMouse`: applied to the vertical inversion (`options.invertMouseY`)
- Locking `key.debugF3` also hides entries set to "always on" in the debug options

## Config (`config/settingslocker.yml`)

- Created on the first server start

```yaml
path:
  unlock: <true/false>  # false: the setting cannot be changed
  key: "<key>"          # key to assign (with unlock: false)
  value: <value>        # value to force (with unlock: false)
  active: <true/false>  # false: disable a function (F3+C / G / I, mod messages)
```

## Commands (operator level 2)

- `/locksettings <targets> <unlock|key|value|active> <path> <value>` — change for some players (temporary, reset on rejoin)
- `/locksettings config set <category> <path> <value>` — change for everyone and for players who join later
- `/locksettings config get <path>` — show the current setting
- `/locksettings config reload` — reload the file and apply it to everyone
- `/locksettings config save` — save the current settings to the file (otherwise lost on restart)

## Examples

```yaml
# Force first person view
key.togglePerspective:
  unlock: false
  key: "Unknown"
  cameraType: "FIRST_PERSON"
# Brightness 1000%
options.gamma:
  unlock: false
  value: 10
# Disable hitboxes (F3+B)
key.debugF3+B:
  unlock: false
  value: false
# Disable the debug screen (F3)
key.debugF3:
  unlock: false
  value: false
# Chat: full / system (commands only) / hidden (also blocks sending chat and commands)
options.chat.visibility:
  unlock: false
  value: hidden
# Disable typing in chat
chat.editBox:
  unlock: false
# Disable the OptiFine zoom key
of.key.zoom:
  unlock: false
  key: "Unknown"
# Hide this mod's chat messages (join / restricted action)
settingslocker.joinMessage:
  active: false
settingslocker.restrictedMessage:
  active: false
```

## Credits

- Parts of the implementation are based on [ClouserSettingsLocker](https://github.com/Mortimer-Kerman/ClouserSettingsLocker)
