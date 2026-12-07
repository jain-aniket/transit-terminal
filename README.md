# Transit Terminal

Real-time bus tracking for transit agencies that don't have it yet.

Plenty of small transit systems publish a static GTFS schedule but no live vehicle locations, so riders can't see where the bus actually is. Transit Terminal turns a cheap ruggedized Android tablet mounted in each bus into a GPS beacon, and a small cloud service turns those pings into a standard **GTFS-Realtime** feed that trip planners already know how to read.

![Kiosk dashboard](docs/dashboard.png)

## How it works

![Architecture](docs/architecture.png)

**The tablet app** is written in Kotlin and runs location tracking as a foreground service so Android won't kill it to save power. Every fix is written to a Room database first and then posted to the server. When the bus drives through a dead zone, points stay in the local cache and the newest one goes out as soon as the connection comes back.

**Kiosk mode** uses Android's Lock Task API so drivers and passengers can't leave the app or change settings. An operator opens the config screen with a hardware button combo and a hashed admin PIN, then assigns the tablet its Bus ID.

**The server** is a Dockerized Flask app on Google Cloud Run. It stores the latest position for each vehicle in Redis, matches the vehicle to a trip using the agency's static GTFS schedule loaded into SQLite, and serves a protobuf `VehiclePosition` feed at `/gtfs-rt.pb`.

![Operator PIN screen](docs/pin.png)

## Stack

| Layer | Tech |
| --- | --- |
| Tablet | Kotlin, Fused Location Provider, Room, Retrofit, Coroutines, Material 3 |
| Device management | Lock Task mode, Device Admin receiver, boot receiver |
| Backend | Python, Flask, Redis, SQLite, `gtfs-realtime-bindings` |
| Infra | Docker, Google Cloud Run |

## Status

Built with the Berkeley transit community in mind. The tracker and feed work end to end against a sample GTFS schedule. Remaining work is hardware selection, cellular data plans and validating the feed against a full agency schedule.

> UI images in `docs/` are design renders of the app, generated from the HTML in `docs/render/`.
