# Transit Tracker
Retrofit public transit to broadcast live location data in GTFS-RT format, assuming existing GTFS feed. 

## TODO:

### figure out actual server deployment 
- [x] redis
- [x] docker 
- [x] google cloud run 
- [ ] domain
- [ ] CDN 

### make the UI prettier 
- [x] material 3 
- [x] fix light/dark theme clashes 
- [x] change homescreen buttons including kiosk button to be rounder/pill/pebble 
- [ ] fix light theme PIN entry 
- [ ] change latest timestamp from "last sync at timestamp" to "time ago in seconds" 

### functionality 
- [x] fix 334 unsent points on install
- [x] fix insta-crash on real device
- [x] exit kiosk mode 
- [x] way to pause transmission !! 
- [x] better handling points when in bus ID config screen (sends unsent, doesn't get new)
- [x] figure out what needs to be in gitignore 
- [ ] better handling of backlog of multiple unsent points 
- [ ] UNIT GODDAMN TESTING
- [ ] BUG: swapping light/dark theme during ID config reverts ID choice

### Demo
- [x] contact the Berkeley Transit guys
- [x] make a more complete example with a static GTFS feed 
- [ ] validate complete example feed
- [ ] figure out hardware 
- [ ] figure out SIM stuff

