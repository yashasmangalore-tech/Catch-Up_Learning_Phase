# Campus Radar – GPS Radar App (Campus Assassin mini project)

An Android app built with **Kotlin + Jetpack Compose** that shows a map-less radar.
You are the dot in the centre, and your "prey" (a hardcoded campus coordinate) is placed by
real distance and direction.

## Features
- Runtime location permission, with a friendly screen when denied (retry + open settings)
- Live GPS via `FusedLocationProviderClient` (high accuracy, update every ~2 s)
- Radar drawn on a Compose `Canvas` (no map)
- Distance (Haversine formula) and bearing shown on screen
- Proximity zones: **Cold** (>500 m), **Warm** (100–500 m), **Hot** (<100 m)
- **Bonus:** radar rotates with the phone's compass
- **Bonus:** GPS jitter smoothing with a moving average (last 5 fixes)
- **Level 2:** tracking runs in a Foreground Service with a persistent notification
  ("Hunting active – prey 120 m NE") and a Stop button; keeps working when minimised

## How to run
1. Clone the repo and open it in Android Studio.
2. Set the prey coordinate in `GeoUtils.kt` (`PreyConfig`).
3. Connect a phone with USB debugging and press Run.
4. Allow location access, press **Start hunting**, and walk around outside.

## Project structure
| File | What it does |
|---|---|
| `MainActivity.kt` | Permission handling and main screens |
| `RadarView.kt` | The radar drawing on a Canvas |
| `LocationTrackingService.kt` | Foreground service: GPS, compass, smoothing, notification |
| `TrackingRepository.kt` | Shared state between the service and the UI |
| `GeoUtils.kt` | Haversine, bearing, compass directions, zones, prey location |

## Screenshots
[Screenshot 1](screenshots/CR_1.png)

[Screenshot 2](screenshots/CR_2.png)

## Known limitations
- The prey location is hardcoded (`PreyConfig` in `GeoUtils.kt`), so the app must be rebuilt to change it.
- Compass uses magnetic north (not true north) and works best with the phone held flat.
- Moving average is used for smoothing; a Kalman filter is a possible future improvement.

## Future improvements
- **Change the prey location from inside the app:** a text field to paste coordinates copied from
  Google Maps, plus a "use my location" button for testing. The coordinate would be saved on the
  phone so it survives restarts. (The prey would move out of `PreyConfig` and into the shared state.)
- **Moving prey:** receive live locations of other players (e.g. via Firebase) instead of a fixed point.
- **Kalman filter** in place of the moving average for smoother GPS.
- **True north** correction for the compass using the device's magnetic declination.
- A sweeping radar animation and sound or vibration cues as you get Hotter.
