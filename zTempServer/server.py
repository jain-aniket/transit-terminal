from flask import Flask, request, jsonify
import json

app = Flask(__name__)

@app.route('/api/location', methods=['POST', 'GET'])
def receive_location():
    if request.is_json:
        data = request.get_json()
        print("Received single location data:")
        print(json.dumps(data, indent=4))
        # You would normally return a 200 OK response
        # For now, just acknowledging receipt.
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

if __name__ == '__main__':
    # Run on all available network interfaces (0.0.0.0)
    # and on a specific port (e.g., 5000)
    app.run(host='0.0.0.0', port=4004, debug=True)