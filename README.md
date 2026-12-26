# Infinite Horizons

Native Android 3D open-world driving game built with **Kotlin**, **Jetpack Compose**, a custom **OpenGL ES 3.0** engine, **Google Maps SDK for Android**, **Room**, and real-time multiplayer convoys.

## Features
- **OpenGL ES 3.0 3D World**: Golden-hour atmosphere with continuous day/night cycle, animated ocean shader, drifting clouds, procedural terrain, bridges, tunnels, gas stations, garages, skyscrapers, trees, streetlamps, AI traffic, and pedestrians.
- **6 Selectable Vehicles**: Apex GT-R, Solstice V12, Meridian LX, Ridge Hauler, Dune Nomad, and Aurelia S8 with distinct physics, paint customization, spoilers, upgrades, fuel, and damage.
- **7 Game Modes**: Free Roam, Endless Drive, City Driving, Mountain Driving, Off-Road Exploration, Road Trip, and Time Trial.
- **6 Dynamic Weathers**: Sunny, Cloudy, Fog, Rain, Thunderstorm (with lightning), and Snow — each affecting fog visibility and tire grip.
- **Real-World Google Maps Drive**: Tilted 3D Google Maps driving layer synced with live teammate markers and an optional OpenStreetMap Overpass road loader for 3D Horizon view.
- **Real-Time Multiplayer Convoys**:
  - **Cloud Live Sync (Default)**: Firebase Firestore real-time snapshot listeners with Google Sign-In (Jetpack Credential Manager) and zero-trust `firestore.rules`.
  - **WebSocket Relay (Optional)**: Connect to a custom LAN or self-hosted `ws://` / `wss://` server.
- **Procedural Audio**: Real-time `AudioTrack` synthesizer for RPM-mapped engine tone, drift noise, wind, rain, and dual-tone horn.

## Setup
1. **Google Maps API Key** (for live Google Maps tiles):
   - Add `MAPS_API_KEY` in the **Secrets panel in AI Studio** (or local `.env` based on `.env.example`).
   - Enable *Maps SDK for Android* in your Google Cloud project.
2. **Firebase Multiplayer**:
   - Place your provisioned `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml`.
   - Deploy `firestore.rules` to your Firestore database.
3. **Optional WebSocket Relay JSON Protocol**:
   ```json
   { "type": "join", "roomId": "HZ9K4P", "userId": "u1", "displayName": "Alex" }
   { "type": "pose", "roomId": "HZ9K4P", "userId": "u1", "displayName": "Alex", "vehicleId": "SUPERCAR", "paintHex": -16724782, "posX": 0.0, "posY": 0.4, "posZ": -42.0, "lat": 37.77, "lng": -122.41, "yaw": 0.0, "pitch": 0.0, "roll": 0.0, "speedKmh": 120.0, "headlightsOn": true, "onFoot": false, "hornPulseAt": 0 }
   { "type": "chat", "id": "m1", "roomId": "HZ9K4P", "userId": "u1", "senderName": "Alex", "text": "Regroup at the bridge!", "messageType": "PING_REGROUP" }
   ```
   Public internet servers should use `wss://`.
