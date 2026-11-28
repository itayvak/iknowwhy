<div align="center">

# I Know Why

**Open apps on purpose, not on autopilot.**

An Android app that asks one honest question before you open the apps that eat your time,
then shows you what really happened.

Android 12+ · Material You · No account, no ads, nothing leaves your phone · Open source (MIT)

</div>

---

## The idea

Most screen time isn't a decision. A thumb finds Instagram before your brain has an opinion.

Blockers and timers fight that with force, and you end up fighting them back. **I Know Why**
takes a gentler route: it adds a few seconds of *intention* between you and the app. You can always
go in. You just have to know why.

## How it works

**1. Pick your apps.** Choose the apps you want to be more intentional about: social media,
video, games, anything.

**2. Meet the gate.** When you open one, a full-screen pause appears first and asks:

- **Why am I opening this?**
- **What else could I do instead?**
- **How long do I want to spend?** (one tap for 5, 10 or 15 minutes)

Answer, tap **Open**, and you're in. Changed your mind? **Go back** takes you home, no harm done.

**3. Watch the clock, live.** While you're in the app, a live session timer runs in your
notifications. On Android 16 it becomes a Live Update pinned at the top of the notification shade
and on the lock screen. It fills up toward the time you planned and **turns red the moment you
go over**.

**4. See the truth.** Every open is saved with your answers, the time you planned and the time
you actually spent.

## Features

### 🚪 A gate, not a wall
- Full-screen "Are you sure?" pause before tracked apps. Write your own title in Settings.
- Three quick questions; **Open** unlocks only once you've answered all of them.
- No lockouts or punishments. You stay in control.

### 🤫 The secret skip
Showing a friend a post shouldn't mean a questionnaire in front of them. As the gate appears, the
screen stays blank for half a second. **Touch it with two fingers during that moment** and the app
opens right away, before anyone sees a thing. These opens are still logged and timed, and marked as
*Quick open* in your history.

### ⏱️ Live session timer
- Counts up while you're in the app and pauses while the screen is off.
- Progress bar toward your plan, which turns red once you're over.
- Shown as a Live Update (notification shade and lock screen) on Android 16.

### 📖 History
Every app has its own page with a card for each open: when it happened, why you opened it, what you
could have done instead, and **planned vs. actual time** at a glance.

### 📊 Stats
Bar charts of your real usage **by day, week or month**, with your planned time marked on each bar.
Tap a bar for the details: time used, time planned, number of opens.

### 🎨 Made to feel at home
- Material You: colors follow your wallpaper.
- Light and dark themes.
- Google Sans typography.
- Themed icon support on Android 13+.

## Privacy

I Know Why is built to be the opposite of the apps it helps you with.

- **Everything stays on your device.** There are no accounts, analytics or servers. The app
  doesn't even request internet access.
- **It doesn't read your screen.** The accessibility service only learns *which app* came to the
  front, which is the one thing it needs to show the gate. It never reads the content of other
  apps.
- **You can wipe it all.** Settings → *Delete all data* removes your history, session times,
  tracked apps and settings. It asks you to type `DELETE` first, so it can't happen by accident.

## Getting started

I Know Why isn't on the Play Store yet. To try it, build it from source:

1. Clone this repo and open it in [Android Studio](https://developer.android.com/studio).
2. Connect a phone running **Android 12 or newer** and press **Run**.
3. In the app:
   - Tap **Open settings** and turn on **I Know Why** under Accessibility. This is how it notices
     when a tracked app opens.
     > If Android says the setting is restricted (common for apps installed outside the Play Store),
     > go to **Settings → Apps → I Know Why → ⋮ → Allow restricted settings**, then try again.
   - Tap **Allow notifications** to get the live session timer.
   - Switch on the apps you want to track.

That's it. Open one of them and say hello to the gate.

## Built with

- Kotlin and Jetpack Compose with Material 3
- An Android accessibility service, for detecting the app in front and drawing the gate
- On-device SQLite storage
- Android 16 Live Updates (`Notification.ProgressStyle`)
- Google Fonts via downloadable fonts

## License

[MIT](LICENSE). Use it, fork it, make it yours.

---

<div align="center">

*Not "how do I stop?", just "do I know why?"*

</div>
