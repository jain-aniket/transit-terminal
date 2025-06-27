from flask import Flask, request, jsonify, Response
import json
import time
from google.transit import gtfs_realtime_pb2
import sqlite3
import datetime

app = Flask(__name__)


my_data = {
    "C-LINE": {
        'latitude': 37.774929,
        'longitude': -122.419416,
        'timestamp': time.time(),
        'trip_id': None,
        'route_id': '17652'
    },
    "H-LINE": {
        'latitude': 37.774929,
        'longitude': -122.419416,
        'timestamp': time.time(),
        'trip_id': None,
        'route_id': '17651'
    }, 
    "NSN": {
        'latitude': 37.774929,
        'longitude': -122.419416,
        'timestamp': time.time(),
        'trip_id': None,
        'route_id': '17649'
    },
    "NSS": {
        'latitude': 37.774929,
        'longitude': -122.419416,
        'timestamp': time.time(),
        'trip_id': None,
        'route_id': '17648'
    },
    "P-LINE": {
        'latitude': 37.774929,
        'longitude': -122.419416,
        'timestamp': time.time(),
        'trip_id': None,
        'route_id': '17650'
    },
    "R-LINE": {
        'latitude': 37.774929,
        'longitude': -122.419416,
        'timestamp': time.time(),
        'trip_id': None,
        'route_id': '18685'
    }
}


def update_data(location_update: dict):
    """
    Given a single location JSON payload (with keys 'busId', 'latitude',
    'longitude', and 'timestamp' in ms), update or insert into the global
    my_data dict so that each key is an int bus ID and each value is
    a dict with latitude, longitude, and timestamp in seconds.
    """
    # extract and normalize
    bus_id_raw = location_update.get("busId")
    try:
        bus_id = str(bus_id_raw)
    except (TypeError, ValueError):
        # if busId isn't an integer string, bail out
        return

    lat_raw = location_update.get("latitude")
    lon_raw = location_update.get("longitude")
    try:
        lat = float(lat_raw) if lat_raw is not None else 0.0
    except (TypeError, ValueError):
        lat = 0.0
    try:
        lon = float(lon_raw) if lon_raw is not None else 0.0
    except (TypeError, ValueError):
        lon = 0.0
    ts_ms = location_update.get("timestamp")

    # convert ms→s if it looks like ms
    if isinstance(ts_ms, (int, float)) and ts_ms > 1e11:
        ts = int(ts_ms // 1000)
    else:
        ts = int(ts_ms)

    # --- GTFS trip_id lookup logic ---
    trip_id = None
    route_id = bus_id  # bus_id is the same as route_id
    db_path = 'gtfs_database.db'
    dt = datetime.datetime.fromtimestamp(ts)
    day_of_week = dt.strftime('%A').lower()  # e.g., 'monday'
    date_str = dt.strftime('%Y%m%d')
    time_str = dt.strftime('%H:%M:%S')

    try:
        conn = sqlite3.connect(db_path)
        cur = conn.cursor()
        # 1. Find all service_ids for this day and date
        # cur.execute(f"""
        #     SELECT service_id FROM calendar
        #     WHERE {day_of_week}=1 AND start_date <= ? AND end_date >= ?
        # """, (date_str, date_str))

        cur.execute(f"""
            SELECT service_id FROM calendar
            WHERE {day_of_week}=1 
        """)

        service_ids = [row[0] for row in cur.fetchall()]
        if service_ids:
            # print("MADE IT TO SERVICE IDS")
            # print(service_ids)
            # 2. Find all trip_ids for this route_id and service_id
            q_marks = ','.join(['?']*len(service_ids))
            cur.execute(f"""
                SELECT trip_id FROM trips
                WHERE route_id=? AND service_id IN ({q_marks})
            """, (route_id, *service_ids))
            trip_ids = [row[0] for row in cur.fetchall()]
            if trip_ids:
                # print("MADE IT TO TRIP IDS")
                # print(trip_ids)
                # 3. For each trip_id, get the min/max arrival_time
                best_trip = None
                min_time_diff = float('inf')
                for tid in trip_ids:
                    cur.execute("""
                        SELECT MIN(arrival_time), MAX(arrival_time) FROM stop_times WHERE trip_id=?
                    """, (tid,))
                    min_arr, max_arr = cur.fetchone()
                    def gtfs_time_to_sec(t):
                        if t is None or t == '': return None
                        h, m, s = map(int, t.split(':'))
                        return h*3600 + m*60 + s
                    t_sec = dt.hour*3600 + dt.minute*60 + dt.second
                    min_sec = gtfs_time_to_sec(min_arr)
                    max_sec = gtfs_time_to_sec(max_arr)
                    # If GTFS time is > 24:00:00, adjust t_sec for after-midnight service
                    t_sec_adjusted = t_sec
                    if min_sec is not None and min_sec >= 86400 and t_sec < 86400:
                        t_sec_adjusted += 86400
                    # print(f"Min sec: {min_sec}")
                    # print(f"Max sec: {max_sec}")
                    # print(f"T sec: {t_sec} (adjusted: {t_sec_adjusted})")
                    if min_sec is not None and max_sec is not None and min_sec <= t_sec_adjusted <= max_sec:
                        # print("MADE IT TO MIN SEC")
                        diff = min(abs(t_sec_adjusted - min_sec), abs(t_sec_adjusted - max_sec))
                        if diff < min_time_diff:
                            min_time_diff = diff
                            best_trip = tid
                if best_trip:
                    trip_id = best_trip
        conn.close()
        print(f"Trip ID in update_data func: {trip_id}")
        print(f"Route ID in update_data func: {route_id}")
    except Exception as e:
        print(f"Error looking up trip_id: {e}")

    # update the global dict
    my_data[bus_id] = {
        "latitude": lat,
        "longitude": lon,
        "timestamp": ts,
        "trip_id": trip_id,
        "route_id": route_id
    }


@app.route('/api/location', methods=['POST'])
def receive_location():
    if request.is_json:
        data = request.get_json()
        print("Received single location data:")
        print(json.dumps(data, indent=4))
        # You would normally return a 200 OK response
        # For now, just acknowledging receipt.
        update_data(data)
        return jsonify({"message": "Single location data received"}), 200
    else:
        return jsonify({"error": "Request must be JSON"}), 400

# @app.route('/api/locations', methods=['POST'])
# def receive_locations_batch():
#     if request.is_json:
#         data = request.get_json()
#         print("Received batch location data:")
#         print(json.dumps(data, indent=4))
#         # You would normally return a 200 OK response
#         return jsonify({"message": "Batch location data received"}), 200
#     else:
#         return jsonify({"error": "Request must be JSON"}), 400




feed = gtfs_realtime_pb2.FeedMessage()
feed.header.gtfs_realtime_version = "2.0"

# or use DIFFERENTIAL
feed.header.incrementality = gtfs_realtime_pb2.FeedHeader.FULL_DATASET

# Map bus_id → FeedEntity so we can update in place
entity_map: dict[str, gtfs_realtime_pb2.FeedEntity] = {}



@app.route("/gtfs-rt.pb", methods=["GET"])
def gtfs_rt():
    # Update header timestamp each time
    feed.header.timestamp = int(time.time())

    latest = my_data

    # 2a) Add new or update existing vehicle positions
    for bus_id, info in latest.items():
        str_id = str(bus_id)
        if str_id in entity_map:
            ent = entity_map[str_id]
        else:
            ent = feed.entity.add()
            ent.id = str_id
            ent.vehicle.vehicle.id = str_id
            entity_map[str_id] = ent
        # Always set route_id and trip_id if present
        if "route_id" in info and info["route_id"]:
            ent.vehicle.trip.route_id = str(info["route_id"])
            print(f"Route ID in gtfs_rt func: {info['route_id']}")
        if "trip_id" in info and info["trip_id"]:
            ent.vehicle.trip.trip_id = str(info["trip_id"])
            print(f"Trip ID in gtfs_rt func: {info['trip_id']}")
        vp = ent.vehicle
        vp.position.latitude = info["latitude"]
        vp.position.longitude = info["longitude"]
        vp.timestamp = int(info["timestamp"])

    # 2b) (Optional) – remove buses that disappeared from latest:
    #    You can scan entity_map keys vs latest.keys() and
    #    call feed.entity.remove(idx) on stale ones if needed.
    # 2b) Remove stale buses no longer in latest data
        # current_ids = set(str(k) for k in latest.keys())
        # # Iterate in reverse to safely remove by index
        # for idx in reversed(range(len(feed.entity))):
        #     ent = feed.entity[idx]
        #     if ent.id not in current_ids:
        #         del feed.entity[idx]
        #         del entity_map[ent.id]

    # 3) Serialize & return Protobuf
    body = feed.SerializeToString()
    return Response(
        body,
        mimetype="application/x-protobuf",
        headers={
            "Content-Disposition": "attachment; filename=gtfs-rt.pb"
        },
    )



app.run(host='0.0.0.0', port=4004, debug=True)
