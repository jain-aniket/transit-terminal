from flask import Flask, request, jsonify, Response
import json
import time
from google.transit import gtfs_realtime_pb2

app = Flask(__name__)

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
        bus_id = int(bus_id_raw)
    except (TypeError, ValueError):
        # if busId isn’t an integer string, bail out
        return

    lat = location_update.get("latitude")
    lon = location_update.get("longitude")
    ts_ms = location_update.get("timestamp")

    # convert ms→s if it looks like ms
    if isinstance(ts_ms, (int, float)) and ts_ms > 1e11:
        ts = int(ts_ms // 1000)
    else:
        ts = int(ts_ms)

    # update the global dict
    my_data[bus_id] = {
        "latitude": lat,
        "longitude": lon,
        "timestamp": ts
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

@app.route('/api/locations', methods=['POST'])
def receive_locations_batch():
    if request.is_json:
        data = request.get_json()
        print("Received batch location data:")
        print(json.dumps(data, indent=4))
        # You would normally return a 200 OK response
        return jsonify({"message": "Batch location data received"}), 200
    else:
        return jsonify({"error": "Request must be JSON"}), 400


my_data = {
    123: {
        'latitude': 37.774929,
        'longitude': -122.419416,
        'timestamp': time.time()
    },
    456: {
        'latitude': 37.774929,
        'longitude': -122.419416,
        'timestamp': time.time()
    }
}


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
            # first time seeing this bus → create a new entity
            ent = feed.entity.add()
            ent.id = str_id
            ent.vehicle.vehicle.id = str_id
            # set route_id if you have it
            if "route_id" in info:
                ent.vehicle.trip.route_id = info["route_id"]
            entity_map[str_id] = ent

        # now update its position & timestamp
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
