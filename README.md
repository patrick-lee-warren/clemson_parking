# Clemson Parking Map (Android + Proxy API)

Map-based Android app for the `tigerscommute.com` parking availability feature only.

## Architecture

- `backend/`: FastAPI proxy that merges:
  - parking coordinates from your HAR (`backend/data/parking_pois.json`)
  - live occupancy from `POST /api/ElevenX/ZonesOccupancyStatus`
- `android/`: Jetpack Compose Android app using Google Maps + Retrofit

## Backend

1. Create a virtualenv and install deps:
   - `python3 -m venv .venv`
   - `source .venv/bin/activate`
   - `pip install -r backend/requirements.txt`
2. Run the API:
   - `uvicorn backend.app:app --reload`
3. Test it:
   - `http://127.0.0.1:8000/health`
   - `http://127.0.0.1:8000/v1/parking/zones`

### Deploy Backend (Render, easiest path)

This repo includes `render.yaml` for a simple Render web service deployment of the FastAPI backend.

1. Push this project to a GitHub repo.
2. In Render, create a new Blueprint (or Web Service from repo) and connect that GitHub repo.
3. Render should detect `render.yaml` and create the service automatically.
4. Wait for the deploy to finish, then test:
   - `https://<your-render-service>.onrender.com/health`
   - `https://<your-render-service>.onrender.com/v1/parking/zones`

Notes:
- The first request after idle may be slow on free plans (cold start).
- The backend reads `backend/data/parking_pois.json` from this repo, so make sure that file is committed.

### Regenerate coordinates from a new HAR

- `python3 backend/scripts/extract_parking_pois_from_har.py <your.har> --out backend/data/parking_pois.json`

## Android App

1. Open `android/` in Android Studio.
2. Add a Google Maps API key in `android/local.properties`:
   - `googleMapsApiKey=YOUR_KEY_HERE`
   - (Alternative: set env var `GOOGLE_MAPS_API_KEY`)
3. Make sure the backend is running locally.
4. Run on emulator.

Default backend base URL is set to:
- `http://10.0.2.2:8000/` (Android emulator -> host machine)

If using a physical device, change `PARKING_API_BASE_URL` in `android/app/build.gradle.kts` to your machine's LAN IP.

If deploying the backend, change it to your hosted URL instead, for example:
- `https://<your-render-service>.onrender.com/`

## Notes

- Marker coordinates are extracted from the captured `POIs_And_Routes/ByBounds` response.
- Live space counts come from the site occupancy endpoint and are refreshed every 30 seconds in the app.
- Verify your use complies with the source site's terms and data usage restrictions.
