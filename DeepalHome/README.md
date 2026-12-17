# Deepal Home

An unofficial Android app for the Changan Deepal S07, designed for a tablet on a wall or desk. It
talks to the same Changan cloud service as the official Deepal app.

**Features**

- Dashboard: battery and range, charging (power, time left, charge limit, schedule), lock state,
  a top view of the car with open doors/boot/windows, tyre pressures, cabin and outside
  temperature, warning lights.
- Remote control: climate on/off with temperature and run time, seat heating and ventilation,
  steering-wheel heating, lock/unlock, windows, boot (these need your remote-control PIN),
  lights / horn / both, charge limit, and the charging schedule (start and end time, on/off).
- Find car: the car's position with an "Open in Maps" button when the car reports one (European
  cars currently don't), plus lights / horn / both.
- Telemetry section: every value the car reports, grouped, plus all raw values for troubleshooting.
- Experimental (found in the official app, not yet confirmed on a car): front defrost and
  departure plans (pre-heat or cool at a set time on chosen weekdays).
- Background alerts every ~15 minutes: charging finished, low battery, car left unlocked, door or
  window left open, tyre warning, warning lights.
- Home-screen widget with battery, range, charging and lock state.

## Build and install (short version)

1. Install Android Studio from https://developer.android.com/studio and finish its setup wizard
   (choose **Standard**).
2. **File → Open** and select this folder (the one with `settings.gradle.kts`). Click **Trust
   Project**, then wait for "Gradle sync" to finish. The first time takes 5–15 minutes.
3. On the tablet, turn on **Developer options** (Settings → About tablet → tap **Build number**
   7 times), then turn on **USB debugging** under Developer options.
4. Connect the tablet by USB, accept the "Allow USB debugging?" prompt on the tablet, pick it in
   Android Studio's device list and press the green **Run ▶** button.

A step-by-step version for first-timers is in the guide that came with this project.

## Project layout

| Path | What it is |
| --- | --- |
| `app/src/main/java/com/deepalhome/app/api/` | Changan cloud client: login, telemetry, signed commands (plain Kotlin, no Android code) |
| `.../data/` | Encrypted storage, settings and the repository that the screens, worker and widget share |
| `.../ui/` | Jetpack Compose screens: login, dashboard, controls, settings |
| `.../work/StatusWorker.kt` | Background check every 15 minutes |
| `.../notify/Alerts.kt` | Turns status changes into notifications |
| `.../widget/StatusWidget.kt` | Home-screen widget |

## Notes

- **Unofficial.** Changan can change its service at any time, which could stop the app working
  until it is updated.
- Logging in can sign your phone out of the official app. Use a second account that the car is
  shared with.
- Secrets (tokens, signing key, PIN) are encrypted with an Android Keystore key and never
  backed up.
- The API client is a Kotlin port of the MIT-licensed `deepal_sdk` from
  https://github.com/Sunek0/ha-deepal-alternative. Its request bodies, signatures and telemetry
  parsing were checked against that library.
