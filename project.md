I am trying to make an android application using Kotlin. The idea of the app is to be used on a ruggedized android tablet to be placed inside public buses. The purpose of this tablet is to track the location of the bus for GTFS-RT real-time location services for transit. The android app, using Kotlin, is one part of the project. 

1.  **Core Functionality:**
 *   **Bus ID Configuration:**
        *   A simple setup screen (password protected) to assign a unique `Bus ID` to the app/tablet. This ID is sent with every location update.
    *   **Status Display:**
        *   After configuration, a basic UI showing GPS status (signal strength, fix acquired), network status, last successful data sync time, and Bus ID.
    *   **Persistent GPS Tracking:**
        *   Continuously acquire GPS location (latitude, longitude, speed, heading, timestamp, accuracy) using Android's location services.
        *   Run as a foreground service to ensure it's not easily killed by the OS for power saving.
    *   **Data Transmission:**
        *   Format location data along with a unique `Bus ID` (configurable per tablet/bus).
        *   Send this data packet to a backend server API endpoint via HTTP(S) POST requests over the cellular connection at regular intervals (e.g., every 30 seconds).
    *   **Offline Caching:**
        *   If cellular connection is lost, store unsent location data points locally on the tablet (e.g., in a Room/DataStore).
        *   Attempt to re-send most recent cached data when connectivity is restored.
2.  **Kiosk Mode / Single App Mode (Android Lock Task Mode):**
    *   **Purpose:** Prevent drivers or unauthorized users from exiting the tracking app, changing settings, or using the tablet for other purposes.
    *   **Implementation:**
        *   **Android's Lock Task Mode:** This is the native Android way to implement kiosk mode. The app can programmatically enter Lock Task Mode, making it the only accessible application. Requires device owner permissions (can be set up via ADB or an EMM/MDM).
        *   Operator should be able to press a combination of hardware buttons to view a PIN screen to reach the bus ID configuration screen once again. 
        *   Bus ID can be stored, not in a cache, but in SharedPreferences and then accessed once at the start of the session so that
3.  **Error Handling & Logging:**
    *   Gracefully handle GPS signal loss, network errors.
    *   Basic local logging for troubleshooting.

Other information (Not relevant for application development, just here for context):
1. **Backend: (Not relevant for application development, just here for context)**
    *   API endpoint (HTTP POST) to receive location data.
    *   Real-time storage for current bus locations (e.g., Redis, DynamoDB).
    *   GTFS-Realtime `VehiclePosition` feed generator (using protobufs).
    *   Public HTTP URL to serve the GTFS-RT feed.
2. **Infrastructure: (Not relevant for application development, just here for context)**
    *   Server for backend logic (VPS, serverless).
    *   CDN for GTFS-RT feed URL.
    *   Mobile data plans for tablets.


Please, create a highly detailed plan for the structure and then implementation of the android application based on the guidelines and specifications above.



figure out actual server deployment 
- [x] redis
- [x] docker (DONE)
- [x] google cloud run (DONE)
- [ ] domain
- [ ] CDN 

make the UI prettier 
- [x] material 3 
- [x] fix light/dark theme clashes 
- [x] change homescreen buttons including kiosk button to be rounder/pill/pebble 
- [ ] fix light theme PIN entry 
- [ ] change latest timestamp from "last sync at timestamp" to "time ago in seconds" 

functionality 
- [x] fix 334 unsent points on install
- [x] fix insta-crash on real device
- [x] exit kiosk mode 
- [x] way to pause transmission !! 
- [x] better handling points when in bus ID config screen (sends unsent, doesn't get new)
- [x] figure out what needs to be in gitignore 
- [ ] better handling of backlog of multiple unsent points
- [ ] UNIT GODDAMN TESTING
- [ ] BUG: swapping light/dark theme during ID config reverts ID choice

Demo
- [x] contact the Berkeley Transit guys
- [ ] make a more complete example with a static GTFS feed 
- [ ] figure out hardware 
- [ ] figure out SIM stuff

