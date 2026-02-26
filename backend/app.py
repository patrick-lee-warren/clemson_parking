from __future__ import annotations

import json
import time
from pathlib import Path
from typing import Any

import httpx
from fastapi import FastAPI, HTTPException, Query
from fastapi.middleware.cors import CORSMiddleware

BASE_URL = 'https://www.tigerscommute.com'
OCCUPANCY_PATH = '/api/ElevenX/ZonesOccupancyStatus'
DATA_FILE = Path(__file__).parent / 'data' / 'parking_pois.json'
CACHE_TTL_SECONDS = 20


def load_poi_dataset() -> list[dict[str, Any]]:
    rows = json.loads(DATA_FILE.read_text(encoding='utf-8'))
    return rows


POI_ROWS = load_poi_dataset()
POI_BY_ZONE_ID = {int(r['zone_id']): r for r in POI_ROWS}
ZONE_IDS = sorted(POI_BY_ZONE_ID.keys())

_cache: dict[str, Any] = {'timestamp': 0.0, 'payload': None}

app = FastAPI(title='Parking Map API', version='0.1.0')
app.add_middleware(
    CORSMiddleware,
    allow_origins=['*'],
    allow_credentials=False,
    allow_methods=['*'],
    allow_headers=['*'],
)


@app.get('/health')
def health() -> dict[str, Any]:
    return {'ok': True, 'zones': len(ZONE_IDS)}


async def fetch_occupancy() -> list[dict[str, Any]]:
    payload = {
        'zone_ids': ZONE_IDS,
        'include_dynamic_zones': True,
        'include_physical_zones': True,
        'include_subzones': True,
    }
    headers = {
        'content-type': 'application/json',
        'origin': BASE_URL,
        'referer': f'{BASE_URL}/public/home.aspx',
        'user-agent': 'ParkingMapProxy/0.1',
    }
    timeout = httpx.Timeout(15.0)
    async with httpx.AsyncClient(timeout=timeout) as client:
        resp = await client.post(f'{BASE_URL}{OCCUPANCY_PATH}', json=payload, headers=headers)
        resp.raise_for_status()
        body = resp.json()
    if not body.get('IsSuccessful'):
        raise HTTPException(status_code=502, detail='Upstream occupancy API returned unsuccessful response')
    result = body.get('Result') or []
    return result


def normalize_category(categories: list[str]) -> str:
    return categories[0] if categories else 'Unknown'


def availability_status(vacant: int) -> str:
    if vacant <= 0:
        return 'full'
    if vacant < 5:
        return 'low'
    return 'available'


async def get_cached_or_live_merged() -> dict[str, Any]:
    now = time.time()
    if _cache['payload'] is not None and (now - _cache['timestamp']) < CACHE_TTL_SECONDS:
        return _cache['payload']

    occupancy_rows = await fetch_occupancy()
    by_zone: dict[int, dict[str, Any]] = {}
    for row in occupancy_rows:
        subzone_id = row.get('subzone_id')
        zone_id = row.get('zone_id')
        # Prefer exact physical lots (top-level rows in detailed request have subzone_id null and zone_id = lot id)
        if subzone_id is None and isinstance(zone_id, int) and zone_id in POI_BY_ZONE_ID:
            by_zone[zone_id] = row

    merged = []
    for zone_id in ZONE_IDS:
        poi = POI_BY_ZONE_ID[zone_id]
        occ = by_zone.get(zone_id, {})
        occupied = int(occ.get('occupied', 0) or 0)
        vacant = int(occ.get('vacant', 0) or 0)
        categories = poi.get('categories') or []
        merged.append(
            {
                'zone_id': zone_id,
                'zone_name': occ.get('zone_name') or poi.get('zone_name') or poi.get('marker_name'),
                'marker_name': poi.get('marker_name'),
                'lat': poi['lat'],
                'lng': poi['lng'],
                'occupied': occupied,
                'vacant': vacant,
                'total': occupied + vacant,
                'status': availability_status(vacant),
                'category': normalize_category(categories),
                'categories': categories,
                'external_map_url': poi.get('external_map_url') or None,
            }
        )

    payload = {
        'updated_at_epoch_ms': int(now * 1000),
        'count': len(merged),
        'categories': sorted({c for row in merged for c in row.get('categories', [])}),
        'zones': merged,
    }
    _cache['timestamp'] = now
    _cache['payload'] = payload
    return payload


@app.get('/v1/parking/zones')
async def get_parking_zones(category: str | None = Query(default=None)) -> dict[str, Any]:
    payload = await get_cached_or_live_merged()
    if not category:
        return payload

    requested = category.strip().lower()
    filtered = [z for z in payload['zones'] if any(c.lower() == requested for c in z.get('categories', []))]
    return {
        **payload,
        'count': len(filtered),
        'zones': filtered,
        'active_category': category,
    }
