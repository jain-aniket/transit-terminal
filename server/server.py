"""
server.py

Flask application exposing two endpoints:
  1) POST /api/location: accepts a single vehicle location update (JSON) and stores it in Redis.
  2) GET /gtfs-rt.pb: generates a GTFS Realtime protobuf feed based on stored locations.

Data storage:
  - Uses Redis hash (name from DATABASE_NAME) to maintain latest vehicle info.
  - If Redis is unreachable or misconfigured (e.g., DB index out of range), the app logs a warning and serves without Redis.

Redis connectivity:
  - Parses PUBLIC_ENDPOINT; supports host:port strings or separate REDIS_PORT.
  - Defaults to DB 0 on invalid or out-of-range DATABASE_NUM.
  - Catches both ConnectionError and ResponseError (e.g., DB index out of range) at init and at runtime.

GTFS trip lookup:
  - Connects to local SQLite GTFS database (gtfs_database.db) to infer trip_id.

Environment variables:
  - PUBLIC_ENDPOINT: Redis host or host:port
  - REDIS_PORT: Redis port (optional)
  - DATABASE_NUM: Redis database index (int)
  - DATABASE_NAME: Redis hash name for storing vehicle data
  - REDIS_PASSWORD: (optional) password for Redis access
"""

from flask import Flask, request, jsonify, Response
import json
import time
import os
import sqlite3
import datetime
import redis
from google.transit import gtfs_realtime_pb2

from dotenv import load_dotenv

load_dotenv() # This line loads the variables from .env

app = Flask(__name__)

# -----------------------------------------------------------------------------
# Redis client initialization
# -----------------------------------------------------------------------------

# Read Redis configuration from environment
# Read Redis configuration from environment variables
PUBLIC_ENDPOINT = os.getenv('PUBLIC_ENDPOINT', 'localhost')
REDIS_PORT_ENV = os.getenv('REDIS_PORT', '6379')
DATABASE_NUM = os.getenv('DATABASE_NUM', '0')
DATABASE_NAME = os.getenv('DATABASE_NAME', 'beartransit-gtfs-rt')
REDIS_PASSWORD = os.getenv('REDIS_PASSWORD', None)  # Default to None if not set


# Parse host and port
if ':' in PUBLIC_ENDPOINT and not PUBLIC_ENDPOINT.startswith('redis://'):
    host_part, port_part = PUBLIC_ENDPOINT.rsplit(':', 1)
    REDIS_HOST = host_part
    try:
        REDIS_PORT = int(port_part)
    except ValueError:
        REDIS_PORT = int(REDIS_PORT_ENV) if REDIS_PORT_ENV else 6379
else:
    REDIS_HOST = PUBLIC_ENDPOINT
    REDIS_PORT = int(REDIS_PORT_ENV) if REDIS_PORT_ENV else 6379

# Determine Redis DB index, fallback to 0 on error
try:
    REDIS_DB = int(DATABASE_NUM) if DATABASE_NUM is not None else 0
except ValueError:
    print(f"Warning: Invalid DATABASE_NUM '{DATABASE_NUM}', defaulting to DB 0.")
    REDIS_DB = 0

# Initialize Redis client with error handling for ConnectionError & ResponseError
redis_client = None
try:
    tmp_client = redis.Redis(
        host=REDIS_HOST,
        port=REDIS_PORT,
        db=REDIS_DB,
        password=REDIS_PASSWORD,
        decode_responses=True
    )
    # Test connectivity and DB validity
    tmp_client.ping()
    redis_client = tmp_client
except (redis.exceptions.ConnectionError, redis.exceptions.ResponseError) as e:
    print(f"Warning: Redis init failed at {REDIS_HOST}:{REDIS_PORT}, DB {REDIS_DB} - {e}")
    redis_client = None

# -----------------------------------------------------------------------------
# Function: update_data
# -----------------------------------------------------------------------------

route_map = {
    "C": 17652,
    "H": 17651,
    "NSN": 17649,
    "NSS": 17648,
    "P": 17650,
    "R": 18685
}

def update_data(location_update: dict):
    """
    Process a single location JSON payload and store normalized data in Redis.

    Args:
        location_update (dict): must include keys:
            - busId: identifier
            - latitude, longitude
            - timestamp: seconds or ms

    Notes:
      - If redis_client is None, logs an error and skips storage.
      - First hset on a missing hash auto-creates it.
    """
    if not redis_client:
        print("Error: Redis client unavailable; skipping update_data.")
        return

    # Normalize busId
    bus_id = str(location_update.get("busId", "")).strip()
    bus_id = str(route_map.get(bus_id, None))
    if not bus_id:
        return

    # Parse coordinates
    try:
        lat = float(location_update.get("latitude", 0.0))
    except (TypeError, ValueError):
        lat = 0.0
    try:
        lon = float(location_update.get("longitude", 0.0))
    except (TypeError, ValueError):
        lon = 0.0

    # Normalize timestamp from ms->s
    ts_raw = location_update.get("timestamp", 0)
    if isinstance(ts_raw, (int, float)) and ts_raw > 1e11:
        ts = int(ts_raw // 1000)
    else:
        ts = int(ts_raw)

    # GTFS trip lookup via SQLite
    trip_id = None
    route_id = bus_id
    try:
        dt = datetime.datetime.fromtimestamp(ts)
        day = dt.strftime('%A').lower()
        conn = sqlite3.connect('gtfs_database.db')
        cur = conn.cursor()
        cur.execute(f"SELECT service_id FROM calendar WHERE {day}=1")
        services = [r[0] for r in cur.fetchall()]
        if services:
            q = ','.join(['?'] * len(services))
            cur.execute(
                f"SELECT trip_id FROM trips WHERE route_id=? AND service_id IN ({q})",
                (route_id, *services)
            )
            tids = [r[0] for r in cur.fetchall()]
            if tids:
                now_s = dt.hour*3600 + dt.minute*60 + dt.second
                best, mind = None, float('inf')
                for tid in tids:
                    cur.execute(
                        "SELECT MIN(arrival_time), MAX(arrival_time) FROM stop_times WHERE trip_id=?",
                        (tid,)
                    )
                    min_t, max_t = cur.fetchone()
                    def to_s(t):
                        if not t: return None
                        h,m,s = map(int, t.split(':'))
                        return h*3600+m*60+s
                    lo, hi = to_s(min_t), to_s(max_t)
                    curr = now_s + (86400 if lo and lo >= 86400 and now_s < 86400 else 0)
                    if lo and hi and lo <= curr <= hi:
                        diff = min(abs(curr-lo), abs(curr-hi))
                        if diff < mind:
                            mind, best = diff, tid
                trip_id = best
        conn.close()
    except Exception as e:
        print(f"Trip lookup error: {e}")

    record = {"latitude": lat, "longitude": lon, "timestamp": ts,
              "trip_id": trip_id, "route_id": route_id}
    # Store to Redis, catch any DB range or connectivity errors
    try:
        redis_client.hset(DATABASE_NAME, bus_id, json.dumps(record))
    except redis.exceptions.ResponseError as e:
        print(f"Warning: hset failed (DB out of range?): {e}")
    except Exception as e:
        print(f"Redis hset error: {e}")

@app.route('/api/location', methods=['POST'])
def receive_location():
    """
    Receive a single location update via POST JSON.
    """
    if not request.is_json:
        return jsonify({"error": "Request must be JSON"}), 400
    update_data(request.get_json())
    return jsonify({"message": "Single location data received"}), 200

# -----------------------------------------------------------------------------
# GTFS-RT feed
# -----------------------------------------------------------------------------
feed = gtfs_realtime_pb2.FeedMessage()
feed.header.gtfs_realtime_version = "2.0"
feed.header.incrementality = gtfs_realtime_pb2.FeedHeader.FULL_DATASET
entities: dict[str, gtfs_realtime_pb2.FeedEntity] = {}

@app.route('/gtfs-rt.pb', methods=['GET'])
def gtfs_rt():
    """
    Serve GTFS Realtime protobuf based on Redis-stored positions.
    """
    feed.header.timestamp = int(time.time())
    positions = {}
    if redis_client:
        try:
            raw = redis_client.hgetall(DATABASE_NAME) or {}
            positions = {k: json.loads(v) for k, v in raw.items()}
        except redis.exceptions.ResponseError as e:
            print(f"Warning: hgetall failed (DB out of range?): {e}")
        except Exception as e:
            print(f"Redis hgetall error: {e}")
    else:
        print("Warning: Redis client unavailable; serving empty feed.")

    for bid, info in positions.items():
        ent = entities.get(bid) or feed.entity.add()
        ent.id = bid
        ent.vehicle.vehicle.id = bid
        entities[bid] = ent
        if info.get("route_id"): ent.vehicle.trip.route_id = str(info["route_id"])
        if info.get("trip_id"): ent.vehicle.trip.trip_id = str(info["trip_id"])
        vp = ent.vehicle
        vp.position.latitude = info["latitude"]
        vp.position.longitude = info["longitude"]
        vp.timestamp = int(info["timestamp"])

    body = feed.SerializeToString()
    return Response(body,
                    mimetype="application/x-protobuf",
                    headers={"Content-Disposition": "attachment; filename=gtfs-rt.pb"})

# if __name__ == '__main__':
#     app.run(host='0.0.0.0', port=4004, debug=True)
