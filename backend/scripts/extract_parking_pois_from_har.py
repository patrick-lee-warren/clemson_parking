import argparse
import base64
import json
from pathlib import Path
from typing import Any


def decode_content_text(content: dict[str, Any]) -> str:
    text = content.get('text', '')
    if content.get('encoding') == 'base64':
        return base64.b64decode(text).decode('utf-8', 'replace')
    return text


def extract_parking_dataset(har_path: Path) -> list[dict[str, Any]]:
    har = json.loads(har_path.read_text(encoding='utf-8'))
    entries = har.get('log', {}).get('entries', [])
    by_bounds = next(
        e for e in entries if 'POIs_And_Routes/ByBounds' in e.get('request', {}).get('url', '')
    )
    payload = json.loads(decode_content_text((by_bounds.get('response') or {}).get('content') or {}))

    parking_section = payload.get('Parking', {})
    groups = parking_section.get('POIs', [])

    dedup: dict[int, dict[str, Any]] = {}
    for group in groups:
        category = (group.get('PointOfInterestTypeName') or '').strip()
        for subtype in group.get('SubType', []):
            for poi in subtype.get('POIInfo', []):
                zone_id_raw = poi.get('ExternalPOILocationID')
                if not zone_id_raw:
                    continue
                try:
                    zone_id = int(str(zone_id_raw).strip())
                except ValueError:
                    continue

                addr = poi.get('CustomAddress') or {}
                lat = addr.get('Lat')
                lng = addr.get('Lng')
                if lat is None or lng is None:
                    continue

                row = dedup.setdefault(
                    zone_id,
                    {
                        'zone_id': zone_id,
                        'zone_name': (poi.get('ExternalPOILocationName') or poi.get('PointOfInterestMarkerName') or '').strip(),
                        'marker_name': (poi.get('PointOfInterestMarkerName') or '').strip(),
                        'lat': float(lat),
                        'lng': float(lng),
                        'categories': [],
                        'external_map_url': poi.get('ExternalPOIMapURL') or '',
                    },
                )
                if category and category not in row['categories']:
                    row['categories'].append(category)

    rows = sorted(dedup.values(), key=lambda r: (r['categories'][0] if r['categories'] else '', r['zone_name']))
    return rows


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument('har', type=Path)
    parser.add_argument('--out', type=Path, required=True)
    args = parser.parse_args()

    rows = extract_parking_dataset(args.har)
    args.out.write_text(json.dumps(rows, indent=2), encoding='utf-8')
    print(f'Wrote {len(rows)} parking POIs to {args.out}')


if __name__ == '__main__':
    main()
