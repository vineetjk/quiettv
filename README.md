<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/logo-dark.svg">
  <img src="docs/logo.svg" alt="QuietTV" width="320">
</picture>

A simple, fast home screen for Android TV and Google TV.

[![Release](https://img.shields.io/github/v/release/vineetjk/quiettv?color=0d9488&label=release)](https://github.com/vineetjk/quiettv/releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/vineetjk/quiettv/build.yml?branch=main&label=build)](https://github.com/vineetjk/quiettv/actions/workflows/build.yml)

</div>

![QuietTV on an Acer Google TV](docs/home-screen.png)

## What is QuietTV?

Smart TVs get slower over time. The home screen fills up with ads and recommendations, and apps you never use run in the background.

QuietTV gives you a clean home screen with just **your apps, your HDMI inputs and Settings**, and a script that switches off the junk. Everything is reversible.

Pick the look you like (five of them, including **Glass**, a modern take on Apple TV), add a few **widgets**, and you're done: the first time QuietTV opens, it walks you through it with the remote.

## How it's different

Most tools replace the TV's home screen by switching off Google TV's own one. On some TVs that makes Android crash and restart over and over. It happened on the Acer TV this project was built on.

QuietTV **leaves the TV's home screen alone**. It just catches the Home button and shows itself instead, so your TV keeps working exactly as before underneath. [Read why →](docs/RESEARCH.md)

## Install

👉 **Step-by-step guide: [vineetjk.github.io/quiettv](https://vineetjk.github.io/quiettv/)**

### Easiest: with an Android phone (new)

Download **[QuietTV Setup](https://github.com/vineetjk/quiettv/releases/latest/download/quiettv-setup.apk)** on your phone and open it. It shows you how to turn on developer mode on the TV, finds the TV on your Wi-Fi, and then does the whole setup, asking before every change. Your phone just needs to be on the same Wi-Fi as the TV. The app is new: if anything goes wrong, its "Get help" button opens an issue with the details filled in.

### With a computer

You need a computer on the same Wi-Fi as your TV.

1. **On the TV:** open Settings → System → About and press OK on *Build* seven times. Then go to *Developer options* and turn on **USB debugging** and **Network debugging**.
2. **On the computer:** install [adb](https://developer.android.com/tools/releases/platform-tools) (on a Mac: `brew install android-platform-tools`), then download and unzip the [latest QuietTV release](https://github.com/vineetjk/quiettv/releases/latest).
3. **Run** this from the unzipped folder, with your TV's IP address:

   ```sh
   sh quiettv.sh install 192.168.1.50
   ```

   The TV asks *"Allow debugging?"*. Tick *Always allow* and press **Allow**. Then press Home on your remote.

> **Using an AI coding assistant?** (Claude Code, Codex, Gemini CLI...) Copy the ready-made prompt in
> [SETUP-WITH-AI.md](SETUP-WITH-AI.md). It does all of this with you, step by step, and asks before every change.

## Commands

| Command | What it does |
|---|---|
| `sh quiettv.sh scan <ip>` | Shows what's on your TV and what's safe to turn off. Changes nothing. |
| `sh quiettv.sh clean <ip>` | Turns off junk apps, one by one, asking each time. |
| `sh quiettv.sh tune <ip>` | Turns off animations and the screensaver, sets a sleep timer, and limits apps that run in the background. |
| `sh quiettv.sh install <ip> [apps]` | Installs the home screen. You can pick the apps: `"com.netflix.ninja,com.google.android.youtube.tv"` |
| `sh quiettv.sh status <ip>` | Shows everything QuietTV changed, and anything the TV switched back. |
| `sh quiettv.sh reapply <ip>` | Puts back changes the TV undid (some TVs do this after every restart). |
| `sh quiettv.sh undo <ip>` | Puts your TV back exactly the way it was. |
| `sh quiettv.sh report <ip>` | Collects details to paste into an issue when you need help. |
| `sh quiettv.sh dev <ip> <github-user> [green\|teal]` | Turns on Dev mode: your GitHub contribution graph on the home screen. `dev <ip> off` turns it off. |
| `sh quiettv.sh theme <ip> <look> [widgets]` | Sets the look (`quiet`, `glass`, `shelf`, `midnight` or `paper`) and, if you like, the widgets: `"month,world,countdown,note,storage,uptime"` or `none`. |

Every change is asked about first and saved in a list on the TV. That's how `status`, `reapply` and `undo` work from any computer.

## Looks

The first time QuietTV opens, it asks you to **pick your TV's look**, then which **widgets** you'd like. Change either any time from the **✦ QuietTV** tile. (Set up from a phone? QuietTV Setup asks for the look, and the TV asks about widgets.)

| Look | What it's like |
|---|---|
| **Quiet** | The classic QuietTV look: deep navy, a big clock and rows of apps. |
| **Glass** | A modern take on Apple TV, after its 2025 redesign. The focused app's art fills the whole screen like a poster. Your apps sit on a frosted-glass dock near the bottom, and the time and your widgets float on the same glass, which softly blurs the art behind it. Icons lift, tilt toward where you came from and catch the light as you move. |
| **Shelf** | A big preview of the focused app on top and a dock of rounded app tiles below, in the style of Apple TV. The background glows in the colours of the app you're on. |
| **Midnight** | True black with soft amber, made for OLED TVs and dark rooms. |
| **Paper** | A light, airy look for bright living rooms. |

## Widgets

Small cards on the home screen. They work **offline** (no accounts, no internet) and never take focus, so they never get in the way of the remote.

| Widget | Shows |
|---|---|
| **Calendar** | This week, with today marked. |
| **World clock** | The time in another city (pick from 20). |
| **Countdown** | Days left until a date you pick: a trip, a birthday, a launch. |
| **Note** | A short note of your own, like the Wi-Fi password for guests. |
| **Storage** | Free space on the TV, with a bar that turns red when it's nearly full. |
| **TV on for** | How long since the TV last restarted. Some TVs get slow after days on. |

The home screen shows as many as fit (four in the Quiet, Midnight and Paper looks, two in Glass and Shelf). While Dev mode is on, its graph takes their place, in the rows layout (in your look's colours).

## Using it on the TV

- **OK** opens an app. **Hold OK** (or press Menu) to move it, remove it, or see App info.
- **Add app** puts any installed app on the home screen. **All apps** shows everything.
- **Original home** opens the TV's own home screen once. Press Home to come back.

## Dev mode

For developers: your **GitHub contribution graph** right on the TV, with your yearly total, current and longest streak, and today's count, over a subtle dot-grid backdrop. Your apps and inputs move into their own rows below it, so nothing is ever covered.

![QuietTV in Dev mode, showing a GitHub contribution graph above the apps](docs/dev-mode.png)

Turn it on from the **✦ QuietTV** tile on the home screen: switch on **Dev mode**, type your GitHub username, and pick **GitHub green** or **QuietTV teal**. Or, from a computer:

```sh
sh quiettv.sh dev 192.168.1.50 your-github-name
```

It reads the same public calendar your GitHub profile shows, so no account, password or token is needed, and only public contributions appear. It refreshes every 3 hours, and keeps the last graph so it still shows when you're offline. QuietTV uses about 55 MB of memory in Dev mode.

## If something's off

| Problem | Fix |
|---|---|
| Home opens the old home screen again | `sh quiettv.sh reapply <ip>`. This happens if QuietTV gets "force stopped", so avoid doing that. |
| Apps came back after a restart | `sh quiettv.sh reapply <ip>` |
| I want everything back to normal | `sh quiettv.sh undo <ip>` |

## Need help?

Stuck at any step? You're not on your own:

1. Run `sh quiettv.sh report <ip>`. It collects your TV model, Android version and what QuietTV changed, and leaves out your IP address.
2. [Open an issue](https://github.com/vineetjk/quiettv/issues/new/choose), pick **Setup help**, and paste the report in.

Someone (the author or someone else from the community) will help you sort it out. Got it working on a TV that isn't listed yet? The **My TV** form helps the next person with the same TV.

## Safety

- Apps are only **turned off**, never deleted.
- QuietTV never touches what the TV needs to run: Google Play, Settings, the keyboard, Bluetooth, HDMI inputs, the TV's own home screen or setup app. The full list is in [`lists/protected.txt`](lists/protected.txt).
- The Home-button helper only sees the Home key and which app opened. It can't read your screen or what you type. [Source](app/src/com/quiettv/home/HomeGuard.java)
- QuietTV only goes online when **Dev mode** is on, and then only to github.com to read your public contribution calendar. With Dev mode off, it makes no network requests at all. Widgets never go online.
- Tested on an Acer Google TV (Android 14). Other TVs should work, but use it at your own risk.

## Build it yourself

```sh
sh build.sh                       # needs Java 17 and the Android SDK (platform 34)
sh test/run.sh                    # unit tests (just Java, no Android SDK)
sh quiettv.sh install <ip>        # installs your own build
```

`build.sh` makes two apps: `out/quiettv.apk` (the home screen, for the TV) and `out/quiettv-setup.apk` (QuietTV Setup, for phones). The phone app writes the same list of changes on the TV as `quiettv.sh`, so the two can be mixed.

## Releases

Every build goes through GitHub Actions; nothing is built by hand.

| What | When | Where |
|---|---|---|
| **Check build** | Every push and pull request: script checks, unit tests and a full build of both apps | The run's artifacts |
| **Nightly** (pre-release) | Every night at 2 AM IST, when `main` has changed since the last one. Run it any time from *Actions → nightly → Run workflow*. | [`nightly`](https://github.com/vineetjk/quiettv/releases/tag/nightly), replaced each time |
| **Stable** | When the version in `app/AndroidManifest.xml` is bumped on `main` | [Latest release](https://github.com/vineetjk/quiettv/releases/latest), plus the [setup guide](https://vineetjk.github.io/quiettv/) (`site/`) |

Nightlies are signed with the same key as stable releases, so the two install over each other. "Latest" download links, the setup guide and QuietTV Setup always use the latest **stable** release.

## Thanks

Ideas and lessons from [tv-detox](https://github.com/Ansub/tv-detox), [LtvLauncher](https://github.com/LeanBitLab/LtvLauncher), [FTVLaunchX](https://github.com/codefaktor/FTVLaunchX) and [Projectivy Launcher](https://github.com/spocky/miproja1). MIT License.
